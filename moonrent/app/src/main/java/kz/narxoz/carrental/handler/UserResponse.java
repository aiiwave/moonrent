package kz.narxoz.carrental.handler;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;
import java.util.UUID;
import kz.narxoz.carrental.domain.AppUser;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserResponse(
        UUID id,
        String username,
        String email,
        String fullName,
        String phone,
        @Schema(example = "USER") String role,
        @Schema(example = "ACTIVE") String status,
        OffsetDateTime createdAt) {

    public static UserResponse from(AppUser user) {
        return new UserResponse(user.id(), user.username(), user.email(), user.fullName(), user.phone(),
                user.role().name(), user.status().name(), user.createdAt());
    }
}
