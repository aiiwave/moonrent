package kz.narxoz.carrental.handler;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import kz.narxoz.carrental.domain.AccountStatus;

public record StatusChangeRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "BLOCKED")
        @NotNull(message = "must not be null")
        AccountStatus status) {
}
