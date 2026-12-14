package kz.narxoz.carrental.domain;

import java.math.BigDecimal;

public record CarSearch(String city, CarClass carClass, Transmission transmission, Fuel fuel,
                        BigDecimal minPrice, BigDecimal maxPrice, Integer minSeats, BookingPeriod period,
                        boolean includeInactive, String sort) {

    public static CarSearch all() {
        return new CarSearch(null, null, null, null, null, null, null, null, false, null);
    }
}
