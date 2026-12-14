package kz.narxoz.carrental.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import kz.narxoz.carrental.domain.AccountStatus;
import kz.narxoz.carrental.domain.AppUser;
import kz.narxoz.carrental.domain.Role;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class UserJdbc {

    private static final String COLUMNS = "id, username, email, full_name, phone, role, status, created_at";

    private final JdbcTemplate jdbc;

    public UserJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(UUID id, String username, String email, String passwordHash, String fullName,
                       String phone, Role role) {
        jdbc.update(
                "INSERT INTO app_user (id, username, email, password_hash, full_name, phone, role)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?)",
                id, username, email, passwordHash, fullName, phone, role.name());
    }

    public Optional<AppUser> findById(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM app_user WHERE id = ?", UserJdbc::map, id)
                .stream().findFirst();
    }

    public Optional<AppUser> findByUsername(String username) {
        return jdbc.query("SELECT " + COLUMNS + " FROM app_user WHERE username = ?", UserJdbc::map, username)
                .stream().findFirst();
    }

    public Optional<UUID> findIdByUsername(String username) {
        return jdbc.query("SELECT id FROM app_user WHERE username = ?",
                        (rs, i) -> rs.getObject("id", UUID.class), username)
                .stream().findFirst();
    }

    public Optional<UserCredentials> findCredentials(String username) {
        return jdbc.query("SELECT " + COLUMNS + ", password_hash FROM app_user WHERE username = ?",
                        (rs, i) -> new UserCredentials(map(rs, i), rs.getString("password_hash")), username)
                .stream().findFirst();
    }

    public List<AppUser> findAll() {
        return jdbc.query("SELECT " + COLUMNS + " FROM app_user ORDER BY created_at, username", UserJdbc::map);
    }

    public boolean existsWithRole(Role role) {
        Integer n = jdbc.queryForObject("SELECT count(*) FROM app_user WHERE role = ?", Integer.class, role.name());
        return n != null && n > 0;
    }

    public int updateProfile(UUID id, String fullName, String phone) {
        return jdbc.update("UPDATE app_user SET full_name = ?, phone = ? WHERE id = ?", fullName, phone, id);
    }

    public int updateRole(UUID id, Role role) {
        return jdbc.update("UPDATE app_user SET role = ? WHERE id = ?", role.name(), id);
    }

    public int updateStatus(UUID id, AccountStatus status) {
        return jdbc.update("UPDATE app_user SET status = ? WHERE id = ?", status.name(), id);
    }

    public void insertGrant(UUID id, UUID userId, UUID grantedBy, Role oldRole, Role newRole) {
        jdbc.update("INSERT INTO role_grant (id, user_id, granted_by, old_role, new_role) VALUES (?, ?, ?, ?, ?)",
                id, userId, grantedBy, oldRole.name(), newRole.name());
    }

    private static AppUser map(ResultSet rs, int row) throws SQLException {
        return new AppUser(
                rs.getObject("id", UUID.class),
                rs.getString("username"),
                rs.getString("email"),
                rs.getString("full_name"),
                rs.getString("phone"),
                Role.valueOf(rs.getString("role")),
                AccountStatus.valueOf(rs.getString("status")),
                rs.getObject("created_at", OffsetDateTime.class));
    }
}
