package kz.narxoz.carrental.domain;

public class AccessRuleViolation extends RuntimeException {

    public AccessRuleViolation(String message) {
        super(message);
    }
}
