package kz.narxoz.carrental.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record RentalView(UUID id, String businessKey, RentalStatus status, String title, String customer,
                         OffsetDateTime createdAt, UUID carId, String carName, String photo, String city,
                         LocalDate startDate, LocalDate endDate, BigDecimal totalPrice,
                         boolean childSeat, boolean gps) {
}
