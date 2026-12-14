package kz.narxoz.carrental.handler;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.UUID;
import kz.narxoz.carrental.domain.Car;

public record CarResponse(
        UUID id,
        String brand,
        String model,
        String name,
        int year,
        @Schema(example = "COMFORT") String carClass,
        @Schema(example = "AUTOMATIC") String transmission,
        @Schema(example = "PETROL") String fuel,
        int seats,
        BigDecimal pricePerDay,
        String photo,
        String description,
        UUID locationId,
        String city,
        String location,
        boolean active) {

    public static CarResponse from(Car car) {
        return new CarResponse(car.id(), car.brand(), car.model(), car.displayName(), car.year(),
                car.carClass().name(), car.transmission().name(), car.fuel().name(), car.seats(),
                car.pricePerDay(), car.photo(), car.description(), car.locationId(), car.city(),
                car.locationName(), car.active());
    }
}
