package com.gaze.shared.web;

import io.quarkus.runtime.LaunchMode;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;

/** The simple check the mobile app polls. Platform probes should use /q/health, which also checks the database. */
@Path("/api/v1/health")
@PermitAll
public class HealthResource {

    public record HealthStatus(String status, String service, String environment) {}

    @GET
    public ApiResponse<HealthStatus> health() {
        String environment = LaunchMode.current().getDefaultProfile();
        return ApiResponse.success(new HealthStatus("ok", "gaze-api", environment));
    }
}
