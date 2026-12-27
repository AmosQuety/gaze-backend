package com.gaze.photo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** Every photo id, in the new order. The first becomes the main photo. */
public record PhotoOrderRequest(
        @NotNull @Size(min = 1, max = PhotoRules.MAX_PHOTOS) List<@NotNull UUID> photoIds) {}
