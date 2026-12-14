package kz.narxoz.carrental.domain;

import java.math.BigDecimal;
import java.util.UUID;

public record Car(UUID id, String brand, String model, int year, CarClass carClass, Transmission transmission,
                  Fuel fuel, int seats, BigDecimal pricePerDay, String photo, String description,
                  UUID locationId, String city, String locationName, boolean active) {

    public String displayName() {
        return brand + " " + model;
    }
}
