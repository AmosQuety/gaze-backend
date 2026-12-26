package com.gaze.profile;

import com.gaze.shared.web.ApiResponse;
import io.quarkus.security.Authenticated;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.Path;

@Path("/api/v1/profiles")
@Authenticated
public class ProfileResource {

    @Inject
    ProfileService profiles;

    @GET
    @Path("/me")
    public ApiResponse<ProfileResponse> getMine() {
        return ApiResponse.success(profiles.getMine());
    }

    @PATCH
    @Path("/me")
    public ApiResponse<ProfileResponse> updateMine(@NotNull @Valid ProfileUpdateRequest request) {
        return ApiResponse.success(profiles.updateMine(request));
    }
}
