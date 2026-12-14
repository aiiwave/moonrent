package kz.narxoz.carrental.domain;

import java.util.UUID;

public interface NotificationPort {
    void statusChanged(UUID rentalId, RentalStatus newStatus);
}
