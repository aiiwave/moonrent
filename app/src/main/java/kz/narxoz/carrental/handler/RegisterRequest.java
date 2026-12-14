package kz.narxoz.carrental.handler;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "aigerim", minLength = 3, maxLength = 32)
        @NotBlank(message = "must not be blank")
        @Size(min = 3, max = 32, message = "size must be between 3 and 32")
        @Pattern(regexp = "[A-Za-z0-9._-]*", message = "may contain letters, digits, dot, dash and underscore only")
        String username,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "aigerim@example.kz")
        @NotBlank(message = "must not be blank")
        @Size(max = 120, message = "size must be between 0 and 120")
        @Email(message = "must be a valid email")
        String email,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 8, maxLength = 72)
        @NotBlank(message = "must not be blank")
        @Size(min = 8, max = 72, message = "size must be between 8 and 72")
        String password,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Aigerim Sarsen")
        @NotBlank(message = "must not be blank")
        @Size(max = 100, message = "size must be between 0 and 100")
        String fullName,

        @Schema(example = "+7 701 000 00 00")
        @Size(max = 30, message = "size must be between 0 and 30")
        String phone) {

    @Override
    public String toString() {
        return "RegisterRequest[username=" + username + ", password=***]";
    }
}
