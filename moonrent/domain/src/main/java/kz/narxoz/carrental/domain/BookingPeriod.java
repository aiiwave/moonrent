package kz.narxoz.carrental.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public record BookingPeriod(LocalDate start, LocalDate end) {

    public static final int MAX_DAYS = 60;

    public BookingPeriod {
        if (start == null || end == null) {
            throw new InvalidBookingPeriod("start and end dates are required");
        }
        if (!end.isAfter(start)) {
            throw new InvalidBookingPeriod("end date must be after start date");
        }
        if (ChronoUnit.DAYS.between(start, end) > MAX_DAYS) {
            throw new InvalidBookingPeriod("a rental can last at most " + MAX_DAYS + " days");
        }
    }

    public long days() {
        return ChronoUnit.DAYS.between(start, end);
    }

    public void requireNotBefore(LocalDate today) {
        if (start.isBefore(today)) {
            throw new InvalidBookingPeriod("start date can not be in the past");
        }
    }
}
