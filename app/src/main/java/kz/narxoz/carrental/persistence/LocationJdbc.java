package kz.narxoz.carrental.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import kz.narxoz.carrental.domain.Location;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class LocationJdbc {

    private static final String SELECT =
            "SELECT l.id, l.city, l.name, l.address, l.lat, l.lng,"
                    + " (SELECT count(*) FROM car c WHERE c.location_id = l.id AND c.active) AS cars"
                    + " FROM location l";

    private final JdbcTemplate jdbc;

    public LocationJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Location> findAll() {
        return jdbc.query(SELECT + " ORDER BY l.city, l.name", LocationJdbc::map);
    }

    public Optional<Location> findById(UUID id) {
        return jdbc.query(SELECT + " WHERE l.id = ?", LocationJdbc::map, id).stream().findFirst();
    }

    private static Location map(ResultSet rs, int row) throws SQLException {
        return new Location(
                rs.getObject("id", UUID.class),
                rs.getString("city"),
                rs.getString("name"),
                rs.getString("address"),
                rs.getDouble("lat"),
                rs.getDouble("lng"),
                rs.getInt("cars"));
    }
}
