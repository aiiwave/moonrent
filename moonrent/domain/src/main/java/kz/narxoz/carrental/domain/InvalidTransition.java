package kz.narxoz.carrental.domain;

public class InvalidTransition extends IllegalStateException {

    public InvalidTransition(String message) {
        super(message);
    }
}
