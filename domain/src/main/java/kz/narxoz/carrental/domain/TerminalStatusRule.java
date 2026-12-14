package kz.narxoz.carrental.domain;

public class TerminalStatusRule implements Rule {

    @Override
    public void check(RentalStatus from, RentalStatus to) {
        if (from.isFinal()) {
            throw new InvalidTransition(from + " is final, can not move to " + to);
        }
    }
}
