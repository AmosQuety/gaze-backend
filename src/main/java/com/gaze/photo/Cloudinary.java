package com.gaze.photo;

import com.gaze.shared.error.ApiException;
import com.gaze.shared.error.ErrorCode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.jboss.logging.Logger;

/**
 * Everything that depends on how Cloudinary signs requests. The API secret never leaves this service: the app gets a
 * signature for one upload, and the upload's answer carries a signature that proves Cloudinary stored the file.
 */
@ApplicationScoped
public class Cloudinary {

    private static final Logger LOG = Logger.getLogger(Cloudinary.class);

    /** Formats people's phones produce. Cloudinary refuses anything else before storing it. */
    static final String ALLOWED_FORMATS = "jpg,jpeg,png,webp,heic,heif";

    /** Shrinks very large pictures when they arrive, so no stored photo is wider or taller than this. */
    static final String INCOMING_TRANSFORMATION = "c_limit,w_2000,h_2000";

    /** Where Cloudinary sends the result of its automatic check. */
    public static final String NOTIFICATION_PATH = "/api/v1/cloudinary/notifications";

    /** Cloudinary's advice: refuse a notification signed more than two hours ago. */
    static final Duration NOTIFICATION_MAX_AGE = Duration.ofHours(2);

    private final HttpClient http =
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @Inject
    CloudinarySettings settings;

    /** The fields the app sends with the file. Everything in {@code signed} is covered by the signature. */
    public record UploadForm(String uploadUrl, String apiKey, Map<String, String> signed, String signature) {}

    UploadForm signUpload(String publicId, Instant now) {
        requireConfigured();
        Map<String, String> signed = new TreeMap<>();
        signed.put("allowed_formats", ALLOWED_FORMATS);
        signed.put("overwrite", "false");
        signed.put("public_id", publicId);
        signed.put("timestamp", Long.toString(now.getEpochSecond()));
        signed.put("transformation", INCOMING_TRANSFORMATION);
        if (settings.checksAutomatically()) {
            signed.put("moderation", settings.moderation().orElseThrow());
            signed.put(
                    "notification_url",
                    stripTrailingSlash(settings.publicApiUrl().orElseThrow()) + NOTIFICATION_PATH);
        }
        String uploadUrl = settings.apiUrl() + "/v1_1/" + settings.cloudName().orElseThrow() + "/image/upload";
        return new UploadForm(uploadUrl, settings.apiKey().orElseThrow(), signed, sign(signed));
    }

    /** True when the upload answer really came from Cloudinary for this file and version. */
    boolean isGenuineUpload(String publicId, long version, String signature) {
        requireConfigured();
        String expected = sign(Map.of("public_id", publicId, "version", Long.toString(version)));
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII), signature.getBytes(StandardCharsets.US_ASCII));
    }

    /**
     * True when Cloudinary sent this notification: the signature is the SHA-1 or SHA-256 hex digest of the body, the
     * X-Cld-Timestamp header and the API secret, and the timestamp is recent.
     */
    boolean isGenuineNotification(byte[] body, String timestamp, String signature, Instant now) {
        if (!settings.isConfigured() || timestamp == null || signature == null || !timestamp.matches("[0-9]{1,12}")) {
            return false;
        }
        Instant signedAt = Instant.ofEpochSecond(Long.parseLong(timestamp));
        if (signedAt.isBefore(now.minus(NOTIFICATION_MAX_AGE)) || signedAt.isAfter(now.plus(Duration.ofMinutes(5)))) {
            return false;
        }
        String algorithm = switch (signature.length()) {
            case 40 -> "SHA-1";
            case 64 -> "SHA-256";
            default -> null;
        };
        if (algorithm == null) {
            return false;
        }
        byte[] suffix = (timestamp + settings.apiSecret().orElseThrow()).getBytes(StandardCharsets.UTF_8);
        byte[] signedBytes = new byte[body.length + suffix.length];
        System.arraycopy(body, 0, signedBytes, 0, body.length);
        System.arraycopy(suffix, 0, signedBytes, body.length, suffix.length);
        String expected = HexFormat.of().formatHex(digest(algorithm, signedBytes));
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII),
                signature.toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.US_ASCII));
    }

    String imageUrl(String publicId, long version) {
        requireConfigured();
        // f_auto and q_auto let Cloudinary send each phone the smallest format it can show
        return settings.deliveryUrl() + "/" + settings.cloudName().orElseThrow() + "/image/upload/f_auto,q_auto/v"
                + version + "/" + publicId;
    }

    /** True for files this service signed: they are all under the photos folder. */
    boolean isGazePhoto(String publicId) {
        return publicId != null && publicId.startsWith(settings.folder() + "/");
    }

    String folderFor(java.util.UUID userId) {
        return settings.folder() + "/" + userId;
    }

    /**
     * Removes the file from Cloudinary. Called after the database change is saved; a failure only leaves an unused
     * file behind, so it is logged and not reported to the person.
     */
    void delete(String publicId) {
        if (!settings.isConfigured()) {
            return;
        }
        Map<String, String> signed = new TreeMap<>();
        signed.put("invalidate", "true");
        signed.put("public_id", publicId);
        signed.put("timestamp", Long.toString(Instant.now().getEpochSecond()));
        Map<String, String> form = new TreeMap<>(signed);
        form.put("api_key", settings.apiKey().orElseThrow());
        form.put("signature", sign(signed));
        String body = form.entrySet().stream()
                .map(field -> encode(field.getKey()) + "=" + encode(field.getValue()))
                .collect(Collectors.joining("&"));
        HttpRequest request = HttpRequest.newBuilder(URI.create(
                        settings.apiUrl() + "/v1_1/" + settings.cloudName().orElseThrow() + "/image/destroy"))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                LOG.warnf("Cloudinary did not delete %s: HTTP %d", publicId, response.statusCode());
            }
        } catch (java.io.IOException failure) {
            LOG.warnf(failure, "Cloudinary did not delete %s", publicId);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Cloudinary's signature: the parameters sorted by name, joined as name=value with "&", followed by the API secret,
     * hashed with SHA-1.
     */
    String sign(Map<String, String> parameters) {
        String joined = new TreeMap<>(parameters)
                .entrySet().stream()
                        .map(parameter -> parameter.getKey() + "=" + parameter.getValue())
                        .collect(Collectors.joining("&"));
        return HexFormat.of()
                .formatHex(digest(
                        "SHA-1", (joined + settings.apiSecret().orElseThrow()).getBytes(StandardCharsets.UTF_8)));
    }

    private static byte[] digest(String algorithm, byte[] input) {
        try {
            return MessageDigest.getInstance(algorithm).digest(input);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("Every Java runtime must provide " + algorithm, impossible);
        }
    }

    private static String stripTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private void requireConfigured() {
        if (!settings.isConfigured()) {
            throw new ApiException(ErrorCode.PHOTOS_UNAVAILABLE, "Photo uploads are not set up on this server");
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
