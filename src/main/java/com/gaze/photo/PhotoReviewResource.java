package com.gaze.photo;

import com.gaze.shared.web.ApiResponse;
import io.quarkus.security.Authenticated;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;
import java.util.List;
import java.util.UUID;

/**
 * For moderators only: a person is a moderator when their row in users has the role MODERATOR or SUPER_ADMIN. Every
 * decision adds a row to admin_audit_logs.
 */
@Path("/api/v1/admin")
@Authenticated
public class PhotoReviewResource {

    @Inject
    PhotoReviewStore reviews;

    /** Open to everyone signed in, so the app knows whether to show the review screen. */
    @GET
    @Path("/access")
    public ApiResponse<ReviewAccessResponse> access() {
        return ApiResponse.success(reviews.access());
    }

    @GET
    @Path("/photos")
    public ApiResponse<List<PhotoReviewResponse>> listForReview(
            @QueryParam("status")
                    @DefaultValue("PENDING")
                    @Pattern(regexp = "PENDING|APPROVED|REJECTED", message = "must be PENDING, APPROVED or REJECTED")
                    String status) {
        return ApiResponse.success(reviews.listForReview(status));
    }

    @POST
    @Path("/photos/{id}/review")
    public ApiResponse<PhotoReviewResponse> review(UUID id, @NotNull @Valid PhotoReviewRequest request) {
        return ApiResponse.success(reviews.review(id, request.decision()));
    }
}
