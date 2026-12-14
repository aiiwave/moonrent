package kz.narxoz.carrental.handler;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProfileRequest(
        @NotBlank(message = "must not be blank")
        @Size(max = 100, message = "size must be between 0 and 100")
        String fullName,

        @Size(max = 30, message = "size must be between 0 and 30")
        String phone) {
}
