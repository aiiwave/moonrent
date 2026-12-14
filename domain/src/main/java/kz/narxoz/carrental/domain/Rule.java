package kz.narxoz.carrental.domain;

public interface Rule {

    void check(RentalStatus from, RentalStatus to);
}
