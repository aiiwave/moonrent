package kz.narxoz.carrental.domain;

public class CarUnavailable extends RuntimeException {

    public CarUnavailable(String message) {
        super(message);
    }
}
