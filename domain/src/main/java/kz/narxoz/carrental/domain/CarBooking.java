package kz.narxoz.carrental.domain;

import java.util.UUID;

public record CarBooking(UUID carId, BookingPeriod period, boolean childSeat, boolean gps) {
}
