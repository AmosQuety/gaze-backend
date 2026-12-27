package com.gaze.photo;

import com.gaze.shared.web.ApiResponse;
import io.quarkus.security.Authenticated;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import java.util.List;
import java.util.UUID;
import org.jboss.resteasy.reactive.ResponseStatus;

/** Each change answers with all of the person's photos in order, so the app never has to ask again. */
@Path("/api/v1/profiles/photos")
@Authenticated
public class PhotoResource {

    @Inject
    PhotoService photos;

    @GET
    public ApiResponse<List<PhotoResponse>> listMine() {
        return ApiResponse.success(photos.listMine());
    }

    @POST
    @Path("/upload-signature")
    public ApiResponse<UploadSignatureResponse> signUpload() {
        return ApiResponse.success(photos.signUpload());
    }

    @POST
    @ResponseStatus(201)
    public ApiResponse<List<PhotoResponse>> add(@NotNull @Valid AddPhotoRequest request) {
        return ApiResponse.success(photos.add(request));
    }

    @PUT
    @Path("/order")
    public ApiResponse<List<PhotoResponse>> reorder(@NotNull @Valid PhotoOrderRequest request) {
        return ApiResponse.success(photos.reorder(request));
    }

    @DELETE
    @Path("/{id}")
    public ApiResponse<List<PhotoResponse>> delete(UUID id) {
        return ApiResponse.success(photos.delete(id));
    }
}
