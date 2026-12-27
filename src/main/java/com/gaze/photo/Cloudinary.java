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

    String imageUrl(String publicId, long version) {
        requireConfigured();
        // f_auto and q_auto let Cloudinary send each phone the smallest format it can show
        return settings.deliveryUrl() + "/" + settings.cloudName().orElseThrow() + "/image/upload/f_auto,q_auto/v"
                + version + "/" + publicId;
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
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1")
                    .digest((joined + settings.apiSecret().orElseThrow()).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("Every Java runtime must provide SHA-1", impossible);
        }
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
