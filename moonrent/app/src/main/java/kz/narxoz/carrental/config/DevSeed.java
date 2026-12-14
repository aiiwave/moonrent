package kz.narxoz.carrental.config;

import kz.narxoz.carrental.domain.Role;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("dev")
public class DevSeed implements ApplicationRunner {

    private final UserService users;

    public DevSeed(UserService users) {
        this.users = users;
    }

    @Override
    public void run(ApplicationArguments args) {
        users.seed("admin", "admin@moonrent.kz", "admin-dev", "Alice Admin", Role.ADMIN);
        users.seed("manager", "manager@moonrent.kz", "manager-dev", "Mark Manager", Role.MANAGER);
        users.seed("user", "user@moonrent.kz", "user-dev", "Ulan Customer", Role.USER);
    }
}
