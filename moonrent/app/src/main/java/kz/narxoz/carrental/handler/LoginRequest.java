package kz.narxoz.carrental.handler;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "user")
        @NotBlank(message = "must not be blank")
        String username,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "user-dev")
        @NotBlank(message = "must not be blank")
        String password) {

    @Override
    public String toString() {
        return "LoginRequest[username=" + username + ", password=***]";
    }
}
