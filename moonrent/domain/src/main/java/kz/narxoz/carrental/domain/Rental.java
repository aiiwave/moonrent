package kz.narxoz.carrental.domain;

import java.util.UUID;

public record Rental(UUID id, String businessKey, RentalStatus status, String title) {
}
