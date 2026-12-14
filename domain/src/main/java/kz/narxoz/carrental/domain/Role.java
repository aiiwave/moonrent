package kz.narxoz.carrental.domain;

public enum Role {
    USER,
    MANAGER,
    ADMIN;

    public boolean isStaff() {
        return this != USER;
    }
}
