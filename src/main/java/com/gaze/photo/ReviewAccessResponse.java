package com.gaze.photo;

/** Tells the app whether to show the photo review screen. The API checks again on every review request. */
public record ReviewAccessResponse(boolean canReviewPhotos) {}
