package kz.narxoz.carrental.client;

import java.util.UUID;

public record NotificationRequest(UUID rentalId, String status) {
}
