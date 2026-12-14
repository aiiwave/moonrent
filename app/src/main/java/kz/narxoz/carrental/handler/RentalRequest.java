package kz.narxoz.carrental.handler;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

public record RentalRequest(
        @Schema(description = "Optional. Leave it out and the server assigns the next RR-number.",
                example = "RR-101", maxLength = 40)
        @Size(max = 40, message = "size must be between 0 and 40")
        String businessKey,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "must not be null")
        UUID carId,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2027-03-10")
        @NotNull(message = "must not be null")
        LocalDate startDate,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2027-03-13")
        @NotNull(message = "must not be null")
        LocalDate endDate,

        Boolean childSeat,

        Boolean gps) {
}
