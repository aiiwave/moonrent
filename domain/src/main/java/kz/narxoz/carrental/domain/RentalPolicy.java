package kz.narxoz.carrental.domain;

import java.util.List;
import java.util.Map;

public class RentalPolicy {

    private static final Map<RentalStatus, List<RentalStatus>> ALLOWED = Map.of(
            RentalStatus.REQUESTED, List.of(RentalStatus.APPROVED, RentalStatus.REJECTED, RentalStatus.CANCELLED),
            RentalStatus.APPROVED, List.of(RentalStatus.RENTED, RentalStatus.CANCELLED));

    public RentalStatus move(RentalStatus from, RentalStatus to) {
        if (ALLOWED.getOrDefault(from, List.of()).contains(to)) {
            return to;
        }
        throw new InvalidTransition("Forbidden transition: " + from + " -> " + to);
    }
}
