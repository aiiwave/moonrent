package kz.narxoz.carrental.domain;

public final class AccessPolicy {

    private AccessPolicy() {
    }

    public static void checkRoleChange(AppUser actor, AppUser target, Role newRole) {
        checkTarget(actor, target);
        if (newRole == Role.ADMIN) {
            throw new AccessRuleViolation("ADMIN cannot be granted from the API");
        }
    }

    public static void checkStatusChange(AppUser actor, AppUser target) {
        checkTarget(actor, target);
    }

    private static void checkTarget(AppUser actor, AppUser target) {
        if (actor.id().equals(target.id())) {
            throw new AccessRuleViolation("you cannot change your own account");
        }
        if (target.role() == Role.ADMIN) {
            throw new AccessRuleViolation("an ADMIN account cannot be changed from the API");
        }
    }
}
