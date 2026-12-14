package kz.narxoz.carrental.config;

import kz.narxoz.carrental.domain.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("prod")
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserService users;
    private final String password;
    private final String managerPassword;

    public AdminBootstrap(UserService users, @Value("${app.bootstrap.admin-password:}") String password,
                          @Value("${app.bootstrap.manager-password:}") String managerPassword) {
        this.users = users;
        this.password = password;
        this.managerPassword = managerPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (password.isBlank()) {
            log.info("CSS_ADMIN_PASSWORD is not set: no admin is created");
        } else if (!users.hasRole(Role.ADMIN)) {
            users.seed("admin", "admin@moonrent.kz", password, "Administrator", Role.ADMIN);
        }
        if (managerPassword.isBlank()) {
            log.info("CSS_MANAGER_PASSWORD is not set: no manager is created");
        } else if (!users.hasRole(Role.MANAGER)) {
            users.seed("manager", "manager@moonrent.kz", managerPassword, "Fleet Manager", Role.MANAGER);
        }
    }
}
