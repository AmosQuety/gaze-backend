package com.gaze.photo;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.List;
import java.util.UUID;

/** The steps of each photo operation. Calls to Cloudinary happen outside any database transaction. */
@ApplicationScoped
public class PhotoService {

    @Inject
    PhotoStore store;

    @Inject
    Cloudinary cloudinary;

    public List<PhotoResponse> listMine() {
        return store.listMine();
    }

    public UploadSignatureResponse signUpload() {
        return store.signUpload();
    }

    public List<PhotoResponse> add(AddPhotoRequest request) {
        return store.add(request);
    }

    public List<PhotoResponse> reorder(PhotoOrderRequest request) {
        return store.reorder(request);
    }

    /** The row is deleted first; the file goes afterwards, so a Cloudinary outage never blocks a deletion. */
    public List<PhotoResponse> delete(UUID photoId) {
        PhotoStore.Removed removed = store.remove(photoId);
        cloudinary.delete(removed.publicId());
        return removed.photos();
    }
}
