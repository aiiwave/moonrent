package kz.narxoz.carrental.config;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import kz.narxoz.carrental.domain.BookingPeriod;
import kz.narxoz.carrental.domain.Car;
import kz.narxoz.carrental.domain.CarClass;
import kz.narxoz.carrental.domain.CarNotFound;
import kz.narxoz.carrental.domain.CarSearch;
import kz.narxoz.carrental.domain.Fuel;
import kz.narxoz.carrental.domain.Location;
import kz.narxoz.carrental.domain.PriceCalculator;
import kz.narxoz.carrental.domain.PriceQuote;
import kz.narxoz.carrental.domain.Transmission;
import kz.narxoz.carrental.persistence.CarJdbc;
import kz.narxoz.carrental.persistence.LocationJdbc;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {

    public record Quoted(Car car, PriceQuote quote) {
    }

    private final CarJdbc cars;
    private final LocationJdbc locations;
    private final PriceCalculator calculator;
    private final Clock clock;

    public CatalogService(CarJdbc cars, LocationJdbc locations, PriceCalculator calculator, Clock clock) {
        this.cars = cars;
        this.locations = locations;
        this.calculator = calculator;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Car> search(CarSearch search) {
        return cars.search(search);
    }

    @Transactional(readOnly = true)
    public Car get(UUID id) {
        return cars.findById(id).orElseThrow(() -> new CarNotFound(id.toString()));
    }

    @Transactional(readOnly = true)
    public Quoted quote(UUID carId, BookingPeriod period, boolean childSeat, boolean gps) {
        period.requireNotBefore(LocalDate.now(clock));
        Car car = get(carId);
        return new Quoted(car, calculator.quote(car.pricePerDay(), period, childSeat, gps));
    }

    @Transactional(readOnly = true)
    public List<Location> locations() {
        return locations.findAll();
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    public Car create(String brand, String model, int year, CarClass carClass, Transmission transmission,
                      Fuel fuel, int seats, BigDecimal pricePerDay, String photo, String description,
                      UUID locationId) {
        locations.findById(locationId).orElseThrow(() -> new CarNotFound("location " + locationId));
        UUID id = UUID.randomUUID();
        String image = photo == null || photo.isBlank() ? "/img/cars/placeholder.svg" : photo.trim();
        cars.insert(id, brand.trim(), model.trim(), year, carClass, transmission, fuel, seats, pricePerDay,
                image, description.trim(), locationId);
        return get(id);
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    public Car setActive(UUID id, boolean active) {
        if (cars.setActive(id, active) == 0) {
            throw new CarNotFound(id.toString());
        }
        return get(id);
    }
}
