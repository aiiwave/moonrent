package kz.narxoz.carrental.handler;

import jakarta.validation.constraints.NotNull;

public record ActiveRequest(
        @NotNull(message = "must not be null")
        Boolean active) {
}
