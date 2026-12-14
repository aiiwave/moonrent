package kz.narxoz.carrental.domain;

public class InvalidBookingPeriod extends IllegalArgumentException {

    public InvalidBookingPeriod(String message) {
        super(message);
    }
}
