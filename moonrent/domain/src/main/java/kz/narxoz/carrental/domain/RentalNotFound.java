package kz.narxoz.carrental.domain;

public class RentalNotFound extends RuntimeException {

    public RentalNotFound(String businessKey) {
        super("rental request not found: " + businessKey);
    }
}
