package kz.narxoz.carrental.persistence;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import kz.narxoz.carrental.domain.Rental;
import kz.narxoz.carrental.domain.RentalStatus;
import kz.narxoz.carrental.domain.RentalView;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class RentalJdbc {

    private final JdbcTemplate jdbc;

    public RentalJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(UUID id, String businessKey, RentalStatus status, String title) {
        jdbc.update(
                "INSERT INTO rental_request (id, business_key, status, title) VALUES (?, ?, ?, ?)",
                id, businessKey, status.name(), title);
    }

    public int count(String businessKey) {
        Integer n = jdbc.queryForObject(
                "SELECT count(*) FROM rental_request WHERE business_key = ?", Integer.class, businessKey);
        return n == null ? 0 : n;
    }

    public Optional<RentalStatus> findStatus(String businessKey) {
        return jdbc.query(
                        "SELECT status FROM rental_request WHERE business_key = ?",
                        (rs, i) -> rs.getString("status"), businessKey)
                .stream()
                .findFirst()
                .map(RentalJdbc::toStatus);
    }

    public int updateStatus(String businessKey, RentalStatus status) {
        return jdbc.update(
                "UPDATE rental_request SET status = ? WHERE business_key = ?", status.name(), businessKey);
    }

    public Optional<Rental> findById(UUID id) {
        return jdbc.query(
                        "SELECT id, business_key, status, title FROM rental_request WHERE id = ?",
                        (rs, i) -> new Rental(
                                rs.getObject("id", UUID.class),
                                rs.getString("business_key"),
                                toStatus(rs.getString("status")),
                                rs.getString("title")),
                        id)
                .stream()
                .findFirst();
    }

    public Optional<Rental> findByBusinessKey(String businessKey) {
        return jdbc.query(
                        "SELECT id, business_key, status, title FROM rental_request WHERE business_key = ?",
                        (rs, i) -> new Rental(
                                rs.getObject("id", UUID.class),
                                rs.getString("business_key"),
                                toStatus(rs.getString("status")),
                                rs.getString("title")),
                        businessKey)
                .stream()
                .findFirst();
    }

    public int updateStatusById(UUID id, RentalStatus status) {
        return jdbc.update("UPDATE rental_request SET status = ? WHERE id = ?", status.name(), id);
    }

    public int updateStatusIfCurrent(UUID id, RentalStatus from, RentalStatus to) {
        return jdbc.update(
                "UPDATE rental_request SET status = ? WHERE id = ? AND status = ?",
                to.name(), id, from.name());
    }

    public String nextBusinessKey() {
        return jdbc.queryForObject("SELECT 'RR-' || nextval('rental_key_seq')", String.class);
    }

    public List<RentalView> findViews(UUID customerId) {
        String sql = VIEW_SQL + (customerId == null ? "" : " WHERE r.customer_id = ?") + " ORDER BY r.created_at DESC";
        return customerId == null
                ? jdbc.query(sql, RentalJdbc::toView)
                : jdbc.query(sql, RentalJdbc::toView, customerId);
    }

    public Optional<RentalView> findViewById(UUID id) {
        return jdbc.query(VIEW_SQL + " WHERE r.id = ?", RentalJdbc::toView, id).stream().findFirst();
    }

    private static final String VIEW_SQL =
            "SELECT r.id, r.business_key, r.status, r.title, r.created_at, u.username AS customer,"
                    + " r.car_id, c.brand || ' ' || c.model AS car_name, c.photo, l.city,"
                    + " r.start_date, r.end_date, r.total_price, r.child_seat, r.gps"
                    + " FROM rental_request r"
                    + " LEFT JOIN app_user u ON u.id = r.customer_id"
                    + " LEFT JOIN car c ON c.id = r.car_id"
                    + " LEFT JOIN location l ON l.id = c.location_id";

    private static RentalView toView(ResultSet rs, int row) throws SQLException {
        return new RentalView(
                rs.getObject("id", UUID.class),
                rs.getString("business_key"),
                toStatus(rs.getString("status")),
                rs.getString("title"),
                rs.getString("customer"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("car_id", UUID.class),
                rs.getString("car_name"),
                rs.getString("photo"),
                rs.getString("city"),
                rs.getObject("start_date", LocalDate.class),
                rs.getObject("end_date", LocalDate.class),
                rs.getBigDecimal("total_price"),
                rs.getBoolean("child_seat"),
                rs.getBoolean("gps"));
    }

    private static RentalStatus toStatus(String text) {
        try {
            return RentalStatus.parse(text);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("Unknown status in database: " + text, ex);
        }
    }
}
