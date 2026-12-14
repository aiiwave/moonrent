package kz.narxoz.carrental.domain;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccessPolicyTest {

    private static AppUser user(Role role) {
        return new AppUser(UUID.randomUUID(), "u-" + role, "u@x.kz", "Name", null, role, AccountStatus.ACTIVE, null);
    }

    @Test
    void managerMayGiveAnotherUserTheManagerRole() {
        assertDoesNotThrow(() -> AccessPolicy.checkRoleChange(user(Role.MANAGER), user(Role.USER), Role.MANAGER));
    }

    @Test
    void adminCannotBeGrantedFromTheApi() {
        assertThrows(AccessRuleViolation.class,
                () -> AccessPolicy.checkRoleChange(user(Role.MANAGER), user(Role.USER), Role.ADMIN));
    }

    @Test
    void anAdminAccountCannotBeChanged() {
        assertThrows(AccessRuleViolation.class,
                () -> AccessPolicy.checkRoleChange(user(Role.MANAGER), user(Role.ADMIN), Role.USER));
        assertThrows(AccessRuleViolation.class,
                () -> AccessPolicy.checkStatusChange(user(Role.MANAGER), user(Role.ADMIN)));
    }

    @Test
    void aManagerCannotChangeOrBlockThemself() {
        AppUser me = user(Role.MANAGER);
        assertThrows(AccessRuleViolation.class, () -> AccessPolicy.checkRoleChange(me, me, Role.USER));
        assertThrows(AccessRuleViolation.class, () -> AccessPolicy.checkStatusChange(me, me));
    }

    @Test
    void onlyUserIsNotStaff() {
        org.junit.jupiter.api.Assertions.assertFalse(Role.USER.isStaff());
        org.junit.jupiter.api.Assertions.assertTrue(Role.MANAGER.isStaff());
        org.junit.jupiter.api.Assertions.assertTrue(Role.ADMIN.isStaff());
    }
}
