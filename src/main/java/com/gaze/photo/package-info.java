/**
 * Profile photos. The app uploads the file straight to Cloudinary with a signature from this service, then tells this
 * service about the upload. A person has at most {@link com.gaze.photo.PhotoRules#MAX_PHOTOS} photos; the first one is
 * the main photo.
 */
package com.gaze.photo;
