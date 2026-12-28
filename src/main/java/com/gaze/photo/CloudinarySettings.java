package com.gaze.photo;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;
import java.util.Optional;

/** Empty in local development unless you set the CLOUDINARY_* variables; photo endpoints then answer 503. */
@ConfigMapping(prefix = "gaze.cloudinary")
public interface CloudinarySettings {

    Optional<String> cloudName();

    Optional<String> apiKey();

    Optional<String> apiSecret();

    /**
     * Cloudinary's automatic check, such as aws_rek for the Amazon Rekognition AI Moderation add-on. Empty means
     * every photo waits for a moderator.
     */
    Optional<String> moderation();

    /** This service's public address, which Cloudinary calls with the result of its check. */
    Optional<String> publicApiUrl();

    /** Every upload goes under this folder, then the user's id. */
    @WithDefault("gaze/users")
    String folder();

    @WithDefault("https://api.cloudinary.com")
    String apiUrl();

    @WithDefault("https://res.cloudinary.com")
    String deliveryUrl();

    /** The check needs somewhere to send its result; without an address, photos simply wait for a moderator. */
    default boolean checksAutomatically() {
        return isConfigured() && moderation().isPresent() && publicApiUrl().isPresent();
    }

    default boolean isConfigured() {
        return cloudName().isPresent() && apiKey().isPresent() && apiSecret().isPresent();
    }
}
