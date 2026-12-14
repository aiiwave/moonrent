package kz.narxoz.carrental.config;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import kz.narxoz.carrental.domain.AccessPolicy;
import kz.narxoz.carrental.domain.AccountStatus;
import kz.narxoz.carrental.domain.AppUser;
import kz.narxoz.carrental.domain.DuplicateUser;
import kz.narxoz.carrental.domain.Role;
import kz.narxoz.carrental.domain.UserNotFound;
import kz.narxoz.carrental.persistence.UserJdbc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserJdbc users;
    private final PasswordEncoder encoder;

    public UserService(UserJdbc users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Transactional
    public AppUser register(String username, String email, String password, String fullName, String phone) {
        return create(username, email, password, fullName, phone, Role.USER);
    }

    @Transactional
    public void seed(String username, String email, String password, String fullName, Role role) {
        if (users.findByUsername(normalize(username)).isEmpty()) {
            create(username, email, password, fullName, null, role);
            log.info("seeded {} user {}", role, username);
        }
    }

    @Transactional(readOnly = true)
    public boolean hasRole(Role role) {
        return users.existsWithRole(role);
    }

    @Transactional(readOnly = true)
    public AppUser profile(String username) {
        return users.findByUsername(normalize(username)).orElseThrow(() -> new UserNotFound(username));
    }

    @Transactional
    public AppUser updateProfile(String username, String fullName, String phone) {
        AppUser current = profile(username);
        users.updateProfile(current.id(), fullName.trim(), blankToNull(phone));
        return profile(username);
    }

    @Transactional(readOnly = true)
    public List<AppUser> list() {
        return users.findAll();
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    public AppUser changeRole(String actorName, UUID targetId, Role newRole) {
        AppUser actor = profile(actorName);
        AppUser target = users.findById(targetId).orElseThrow(() -> new UserNotFound(targetId.toString()));
        AccessPolicy.checkRoleChange(actor, target, newRole);
        if (target.role() != newRole) {
            users.updateRole(target.id(), newRole);
            users.insertGrant(UUID.randomUUID(), target.id(), actor.id(), target.role(), newRole);
            log.info("role of {} changed {} -> {} by {}", target.username(), target.role(), newRole, actor.username());
        }
        return users.findById(targetId).orElseThrow(() -> new UserNotFound(targetId.toString()));
    }

    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    public AppUser changeStatus(String actorName, UUID targetId, AccountStatus status) {
        AppUser actor = profile(actorName);
        AppUser target = users.findById(targetId).orElseThrow(() -> new UserNotFound(targetId.toString()));
        AccessPolicy.checkStatusChange(actor, target);
        users.updateStatus(target.id(), status);
        log.info("account {} is now {} (by {})", target.username(), status, actor.username());
        return users.findById(targetId).orElseThrow(() -> new UserNotFound(targetId.toString()));
    }

    private AppUser create(String username, String email, String password, String fullName, String phone, Role role) {
        UUID id = UUID.randomUUID();
        String name = normalize(username);
        try {
            users.insert(id, name, normalize(email), encoder.encode(password), fullName.trim(), blankToNull(phone), role);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateUser();
        }
        return users.findById(id).orElseThrow(() -> new UserNotFound(name));
    }

    static String normalize(String text) {
        return text.trim().toLowerCase(Locale.ROOT);
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
