package kz.narxoz.carrental.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;
import kz.narxoz.carrental.domain.AccessRuleViolation;
import kz.narxoz.carrental.domain.AccountStatus;
import kz.narxoz.carrental.domain.AppUser;
import kz.narxoz.carrental.domain.DuplicateUser;
import kz.narxoz.carrental.domain.Role;
import kz.narxoz.carrental.persistence.UserJdbc;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

class UserServiceTest {

    private final UserJdbc users = mock(UserJdbc.class);
    private final PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
    private final UserService service = new UserService(users, encoder);

    private static AppUser user(String name, Role role) {
        return new AppUser(UUID.randomUUID(), name, name + "@x.kz", "Name " + name, null, role,
                AccountStatus.ACTIVE, null);
    }

    @Test
    void registerStoresABcryptHashAndNeverThePassword() {
        AppUser stored = user("aigerim", Role.USER);
        when(users.findById(any(UUID.class))).thenReturn(Optional.of(stored));

        service.register("  Aigerim ", "Aigerim@Example.KZ", "s3cret-pass", "Aigerim S", "");

        ArgumentCaptor<String> name = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> email = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Role> role = ArgumentCaptor.forClass(Role.class);
        verify(users).insert(any(UUID.class), name.capture(), email.capture(), hash.capture(), anyString(),
                org.mockito.ArgumentMatchers.isNull(), role.capture());
        assertEquals("aigerim", name.getValue());
        assertEquals("aigerim@example.kz", email.getValue());
        assertTrue(hash.getValue().startsWith("{bcrypt}"));
        assertFalse(hash.getValue().contains("s3cret-pass"));
        assertTrue(encoder.matches("s3cret-pass", hash.getValue()));
        assertEquals(Role.USER, role.getValue());
    }

    @Test
    void duplicateUsernameOrEmailIsDuplicateUser() {
        doThrow(new DuplicateKeyException("unique")).when(users)
                .insert(any(), anyString(), anyString(), anyString(), anyString(), any(), any());
        assertThrows(DuplicateUser.class,
                () -> service.register("aigerim", "a@x.kz", "s3cret-pass", "Aigerim", null));
    }

    @Test
    void managerGivesAnotherUserTheManagerRoleAndTheGrantIsRecorded() {
        AppUser manager = user("manager", Role.MANAGER);
        AppUser target = user("aigerim", Role.USER);
        when(users.findByUsername("manager")).thenReturn(Optional.of(manager));
        when(users.findById(target.id())).thenReturn(Optional.of(target));

        service.changeRole("manager", target.id(), Role.MANAGER);

        verify(users).updateRole(target.id(), Role.MANAGER);
        verify(users).insertGrant(any(UUID.class), org.mockito.ArgumentMatchers.eq(target.id()),
                org.mockito.ArgumentMatchers.eq(manager.id()),
                org.mockito.ArgumentMatchers.eq(Role.USER), org.mockito.ArgumentMatchers.eq(Role.MANAGER));
    }

    @Test
    void grantingAdminIsRefusedAndNothingIsWritten() {
        AppUser manager = user("manager", Role.MANAGER);
        AppUser target = user("aigerim", Role.USER);
        when(users.findByUsername("manager")).thenReturn(Optional.of(manager));
        when(users.findById(target.id())).thenReturn(Optional.of(target));

        assertThrows(AccessRuleViolation.class, () -> service.changeRole("manager", target.id(), Role.ADMIN));
        verify(users, never()).updateRole(any(), any());
    }

    @Test
    void blockingYourselfIsRefused() {
        AppUser manager = user("manager", Role.MANAGER);
        when(users.findByUsername("manager")).thenReturn(Optional.of(manager));
        when(users.findById(manager.id())).thenReturn(Optional.of(manager));

        assertThrows(AccessRuleViolation.class,
                () -> service.changeStatus("manager", manager.id(), AccountStatus.BLOCKED));
        verify(users, never()).updateStatus(any(), any());
    }
}
