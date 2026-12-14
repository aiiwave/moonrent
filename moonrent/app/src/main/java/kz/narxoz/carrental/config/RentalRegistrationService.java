package kz.narxoz.carrental.config;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import kz.narxoz.carrental.domain.Car;
import kz.narxoz.carrental.domain.CarBooking;
import kz.narxoz.carrental.domain.CarNotFound;
import kz.narxoz.carrental.domain.CarUnavailable;
import kz.narxoz.carrental.domain.PriceCalculator;
import kz.narxoz.carrental.domain.PriceQuote;
import kz.narxoz.carrental.domain.RentalView;
import kz.narxoz.carrental.domain.DuplicateRental;
import kz.narxoz.carrental.domain.RentalId;
import kz.narxoz.carrental.domain.RentalStatus;
import kz.narxoz.carrental.persistence.CarJdbc;
import kz.narxoz.carrental.persistence.RentalJdbc;
import kz.narxoz.carrental.persistence.RentalJpa;
import kz.narxoz.carrental.persistence.UserJdbc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RentalRegistrationService {

    private final RentalJpa rentals;
    private final RentalJdbc keys;
    private final UserJdbc users;
    private final CarJdbc cars;
    private final PriceCalculator calculator;
    private final Clock clock;

    public RentalRegistrationService(RentalJpa rentals, RentalJdbc keys, UserJdbc users, CarJdbc cars,
                                     PriceCalculator calculator, Clock clock) {
        this.rentals = rentals;
        this.keys = keys;
        this.users = users;
        this.cars = cars;
        this.calculator = calculator;
        this.clock = clock;
    }

    @Transactional
    public RentalView book(RentalId id, String businessKey, CarBooking booking, String username) {
        booking.period().requireNotBefore(LocalDate.now(clock));
        Car car = cars.lockForBooking(booking.carId())
                .filter(Car::active)
                .orElseThrow(() -> new CarNotFound(booking.carId().toString()));
        if (!cars.isFree(car.id(), booking.period())) {
            throw new CarUnavailable("this car is already booked for the selected dates");
        }
        PriceQuote quote = calculator.quote(car.pricePerDay(), booking.period(), booking.childSeat(), booking.gps());
        String key = businessKey == null || businessKey.isBlank() ? keys.nextBusinessKey() : businessKey.trim();
        String title = car.displayName() + ", " + quote.days() + (quote.days() == 1 ? " day" : " days");
        UUID customer = users.findIdByUsername(username).orElse(null);
        try {
            rentals.insertBooking(id.toUuid(), key, RentalStatus.REQUESTED.name(), title, customer, car.id(),
                    booking.period().start(), booking.period().end(), quote.total(), booking.childSeat(),
                    booking.gps());
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateRental(key);
        }
        return keys.findViewById(id.toUuid()).orElseThrow(() -> new IllegalStateException("booking was not stored"));
    }

    @Transactional
    public void register(RentalId id, String businessKey, String title) {
        requireText(businessKey, "businessKey");
        requireText(title, "title");
        try {
            rentals.insert(id.toUuid(), businessKey, RentalStatus.REQUESTED.name(), title);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateRental(businessKey);
        }
    }

    @Transactional
    public void insertTwice(String businessKey) {
        requireText(businessKey, "businessKey");
        rentals.insert(UUID.randomUUID(), businessKey, RentalStatus.REQUESTED.name(), "Toyota Camry, 3 days");
        try {
            rentals.insert(UUID.randomUUID(), businessKey, RentalStatus.REQUESTED.name(), "Toyota Camry again");
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateRental(businessKey);
        }
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be null or blank");
        }
    }
}
