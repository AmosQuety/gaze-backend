package com.gaze.photo;

import java.util.Map;

/**
 * What the app needs to upload one photo straight to Cloudinary: POST the file to uploadUrl as multipart form data with
 * the field "file", plus apiKey as "api_key", signature as "signature" and every entry of fields. Then send publicId,
 * and the version and signature from Cloudinary's answer, to POST /api/v1/profiles/photos. The signature is valid for
 * one hour.
 */
public record UploadSignatureResponse(
        String uploadUrl, String apiKey, String signature, String publicId, Map<String, String> fields) {}
