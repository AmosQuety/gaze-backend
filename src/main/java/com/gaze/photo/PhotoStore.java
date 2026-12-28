package com.gaze.photo;

import com.gaze.account.AccountService;
import com.gaze.account.User;
import com.gaze.shared.error.ApiException;
import com.gaze.shared.error.ErrorCode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The database half of photos. Each method is one transaction and starts by locking the person's account, so the photo
 * limit and the order stay right when two requests arrive together.
 */
@ApplicationScoped
public class PhotoStore {

    /** The photos left after a deletion, and the Cloudinary file that can now be removed. */
    record Removed(List<PhotoResponse> photos, String publicId) {}

    @Inject
    AccountService accounts;

    @Inject
    PhotoRepository photos;

    @Inject
    Cloudinary cloudinary;

    @Inject
    AutomaticCheckRepository automaticChecks;

    @Transactional
    public List<PhotoResponse> listMine() {
        return accounts.findCurrentUser()
                .map(user -> responses(photos.listOwned(user.getId())))
                .orElse(List.of());
    }

    @Transactional
    UploadSignatureResponse signUpload() {
        User user = accounts.lockCurrentUser();
        PhotoRules.requireRoomForOneMore(photos.listOwned(user.getId()).size());
        String publicId = cloudinary.folderFor(user.getId()) + "/" + UUID.randomUUID();
        Cloudinary.UploadForm form = cloudinary.signUpload(publicId, Instant.now());
        return new UploadSignatureResponse(form.uploadUrl(), form.apiKey(), form.signature(), publicId, form.signed());
    }

    @Transactional
    List<PhotoResponse> add(AddPhotoRequest request) {
        User user = accounts.lockCurrentUser();
        // Only this service can sign an upload, and it signs only ids in the person's own folder
        if (!request.publicId().startsWith(cloudinary.folderFor(user.getId()) + "/")
                || !cloudinary.isGenuineUpload(request.publicId(), request.version(), request.signature())) {
            throw new ApiException(ErrorCode.PHOTO_UPLOAD_INVALID, "This upload could not be confirmed");
        }
        if (photos.existsWithPublicId(request.publicId())) {
            throw new ApiException(ErrorCode.PHOTO_ALREADY_ADDED, "This photo is already in your profile");
        }
        List<Photo> current = photos.listOwned(user.getId());
        PhotoRules.requireRoomForOneMore(current.size());
        Photo photo = new Photo(
                user.getId(),
                request.publicId(),
                cloudinary.imageUrl(request.publicId(), request.version()),
                current.size());
        photo.setPrimary(current.isEmpty());
        photos.lockPublicId(request.publicId());
        // Cloudinary may already have reported its check, before the app confirmed the upload
        automaticChecks.takeResult(request.publicId()).ifPresent(photo::applyAutomaticCheck);
        photos.persist(photo);
        List<Photo> all = new ArrayList<>(current);
        all.add(photo);
        return responses(all);
    }

    @Transactional
    List<PhotoResponse> reorder(PhotoOrderRequest request) {
        User user = accounts.lockCurrentUser();
        List<Photo> current = photos.listOwned(user.getId());
        PhotoRules.requireSamePhotos(current, request.photoIds());
        Map<UUID, Photo> byId = current.stream().collect(Collectors.toMap(Photo::getId, Function.identity()));
        List<Photo> inOrder = request.photoIds().stream().map(byId::get).toList();
        applyOrder(inOrder);
        return responses(inOrder);
    }

    @Transactional
    Removed remove(UUID photoId) {
        User user = accounts.lockCurrentUser();
        Photo photo = photos.findOwned(user.getId(), photoId)
                .orElseThrow(() -> new ApiException(ErrorCode.PHOTO_NOT_FOUND, "Photo not found"));
        photos.delete(photo);
        photos.flush();
        List<Photo> left = photos.listOwned(user.getId());
        applyOrder(left);
        return new Removed(responses(left), photo.getCloudinaryPublicId());
    }

    /** Renumbers the photos and makes the first one the main photo. */
    private void applyOrder(List<Photo> inOrder) {
        // The database allows one main photo per person, so the old one must be cleared before the new one is set
        inOrder.forEach(photo -> photo.setPrimary(false));
        photos.flush();
        PhotoRules.renumber(inOrder);
        if (!inOrder.isEmpty()) {
            inOrder.getFirst().setPrimary(true);
        }
    }

    private static List<PhotoResponse> responses(List<Photo> inOrder) {
        return inOrder.stream()
                .sorted(Comparator.comparingInt(Photo::getDisplayOrder))
                .map(PhotoResponse::from)
                .toList();
    }
}
