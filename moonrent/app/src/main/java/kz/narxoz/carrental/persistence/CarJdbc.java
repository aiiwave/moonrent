package kz.narxoz.carrental.persistence;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import kz.narxoz.carrental.domain.BookingPeriod;
import kz.narxoz.carrental.domain.Car;
import kz.narxoz.carrental.domain.CarClass;
import kz.narxoz.carrental.domain.CarSearch;
import kz.narxoz.carrental.domain.Fuel;
import kz.narxoz.carrental.domain.Transmission;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CarJdbc {

    private static final String SELECT =
            "SELECT c.id, c.brand, c.model, c.year, c.car_class, c.transmission, c.fuel, c.seats,"
                    + " c.price_per_day, c.photo, c.description, c.location_id, l.city,"
                    + " l.name AS location_name, c.active"
                    + " FROM car c JOIN location l ON l.id = c.location_id";

    private static final Map<String, String> SORTS = Map.of(
            "price_asc", "c.price_per_day ASC, c.brand, c.model",
            "price_desc", "c.price_per_day DESC, c.brand, c.model",
            "newest", "c.year DESC, c.brand, c.model");

    private final JdbcTemplate jdbc;

    public CarJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Car> search(CarSearch search) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (!search.includeInactive()) {
            sql.append(" AND c.active");
        }
        if (search.city() != null && !search.city().isBlank()) {
            sql.append(" AND l.city = ?");
            args.add(search.city());
        }
        if (search.carClass() != null) {
            sql.append(" AND c.car_class = ?");
            args.add(search.carClass().name());
        }
        if (search.transmission() != null) {
            sql.append(" AND c.transmission = ?");
            args.add(search.transmission().name());
        }
        if (search.fuel() != null) {
            sql.append(" AND c.fuel = ?");
            args.add(search.fuel().name());
        }
        if (search.minPrice() != null) {
            sql.append(" AND c.price_per_day >= ?");
            args.add(search.minPrice());
        }
        if (search.maxPrice() != null) {
            sql.append(" AND c.price_per_day <= ?");
            args.add(search.maxPrice());
        }
        if (search.minSeats() != null) {
            sql.append(" AND c.seats >= ?");
            args.add(search.minSeats());
        }
        if (search.period() != null) {
            sql.append(" AND NOT EXISTS (SELECT 1 FROM rental_request r WHERE r.car_id = c.id")
                    .append(" AND r.status IN ('REQUESTED', 'APPROVED', 'RENTED')")
                    .append(" AND r.start_date < ? AND r.end_date > ?)");
            args.add(search.period().end());
            args.add(search.period().start());
        }
        sql.append(" ORDER BY ").append(orderBy(search.sort()));
        return jdbc.query(sql.toString(), CarJdbc::map, args.toArray());
    }

    private static String orderBy(String sort) {
        String order = sort == null ? null : SORTS.get(sort);
        return order != null ? order : SORTS.get("price_asc");
    }

    public Optional<Car> findById(UUID id) {
        return jdbc.query(SELECT + " WHERE c.id = ?", CarJdbc::map, id).stream().findFirst();
    }

    public Optional<Car> lockForBooking(UUID id) {
        return jdbc.query(SELECT + " WHERE c.id = ? FOR UPDATE OF c", CarJdbc::map, id).stream().findFirst();
    }

    public boolean isFree(UUID carId, BookingPeriod period) {
        Integer busy = jdbc.queryForObject(
                "SELECT count(*) FROM rental_request WHERE car_id = ?"
                        + " AND status IN ('REQUESTED', 'APPROVED', 'RENTED')"
                        + " AND start_date < ? AND end_date > ?",
                Integer.class, carId, period.end(), period.start());
        return busy != null && busy == 0;
    }

    public void insert(UUID id, String brand, String model, int year, CarClass carClass,
                       Transmission transmission, Fuel fuel, int seats, BigDecimal pricePerDay, String photo,
                       String description, UUID locationId) {
        jdbc.update(
                "INSERT INTO car (id, brand, model, year, car_class, transmission, fuel, seats, price_per_day,"
                        + " photo, description, location_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                id, brand, model, year, carClass.name(), transmission.name(), fuel.name(), seats, pricePerDay,
                photo, description, locationId);
    }

    public int setActive(UUID id, boolean active) {
        return jdbc.update("UPDATE car SET active = ? WHERE id = ?", active, id);
    }

    public List<String> cities() {
        return jdbc.queryForList("SELECT DISTINCT city FROM location ORDER BY city", String.class);
    }

    private static Car map(ResultSet rs, int row) throws SQLException {
        return new Car(
                rs.getObject("id", UUID.class),
                rs.getString("brand"),
                rs.getString("model"),
                rs.getInt("year"),
                CarClass.valueOf(rs.getString("car_class")),
                Transmission.valueOf(rs.getString("transmission")),
                Fuel.valueOf(rs.getString("fuel")),
                rs.getInt("seats"),
                rs.getBigDecimal("price_per_day"),
                rs.getString("photo"),
                rs.getString("description"),
                rs.getObject("location_id", UUID.class),
                rs.getString("city"),
                rs.getString("location_name"),
                rs.getBoolean("active"));
    }
}
