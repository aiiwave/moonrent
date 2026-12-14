package kz.narxoz.carrental.domain;

public class CarNotFound extends RuntimeException {

    public CarNotFound(String id) {
        super("car not found: " + id);
    }
}
