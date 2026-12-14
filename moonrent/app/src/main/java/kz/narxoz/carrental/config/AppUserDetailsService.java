package kz.narxoz.carrental.config;

import kz.narxoz.carrental.domain.AccountStatus;
import kz.narxoz.carrental.persistence.UserCredentials;
import kz.narxoz.carrental.persistence.UserJdbc;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class AppUserDetailsService implements UserDetailsService {

    private final UserJdbc users;

    public AppUserDetailsService(UserJdbc users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UserCredentials found = users.findCredentials(UserService.normalize(username))
                .orElseThrow(() -> new UsernameNotFoundException("no such user"));
        return User.withUsername(found.user().username())
                .password(found.passwordHash())
                .roles(found.user().role().name())
                .disabled(found.user().status() == AccountStatus.BLOCKED)
                .build();
    }
}
