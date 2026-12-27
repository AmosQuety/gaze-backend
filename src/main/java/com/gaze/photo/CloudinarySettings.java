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

    /** Every upload goes under this folder, then the user's id. */
    @WithDefault("gaze/users")
    String folder();

    @WithDefault("https://api.cloudinary.com")
    String apiUrl();

    @WithDefault("https://res.cloudinary.com")
    String deliveryUrl();

    default boolean isConfigured() {
        return cloudName().isPresent() && apiKey().isPresent() && apiSecret().isPresent();
    }
}
