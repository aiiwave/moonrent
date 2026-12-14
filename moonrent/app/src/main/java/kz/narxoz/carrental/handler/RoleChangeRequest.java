package kz.narxoz.carrental.handler;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import kz.narxoz.carrental.domain.Role;

public record RoleChangeRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "MANAGER")
        @NotNull(message = "must not be null")
        Role role) {
}
