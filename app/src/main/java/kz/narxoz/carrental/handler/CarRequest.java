package kz.narxoz.carrental.handler;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;
import kz.narxoz.carrental.domain.CarClass;
import kz.narxoz.carrental.domain.Fuel;
import kz.narxoz.carrental.domain.Transmission;

public record CarRequest(
        @NotBlank(message = "must not be blank")
        @Size(max = 60, message = "size must be between 0 and 60")
        String brand,

        @NotBlank(message = "must not be blank")
        @Size(max = 60, message = "size must be between 0 and 60")
        String model,

        @NotNull(message = "must not be null")
        @Min(value = 2000, message = "must be 2000 or later")
        @Max(value = 2100, message = "must be 2100 or earlier")
        Integer year,

        @NotNull(message = "must not be null")
        @Schema(example = "COMFORT")
        CarClass carClass,

        @NotNull(message = "must not be null")
        @Schema(example = "AUTOMATIC")
        Transmission transmission,

        @NotNull(message = "must not be null")
        @Schema(example = "PETROL")
        Fuel fuel,

        @NotNull(message = "must not be null")
        @Min(value = 2, message = "must be at least 2")
        @Max(value = 9, message = "must be at most 9")
        Integer seats,

        @NotNull(message = "must not be null")
        @DecimalMin(value = "1000", message = "must be at least 1000")
        BigDecimal pricePerDay,

        @Size(max = 200, message = "size must be between 0 and 200")
        String photo,

        @NotBlank(message = "must not be blank")
        @Size(max = 400, message = "size must be between 0 and 400")
        String description,

        @NotNull(message = "must not be null")
        UUID locationId) {
}
