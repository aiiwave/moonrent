package kz.narxoz.carrental.domain;

public class DuplicateUser extends RuntimeException {

    public DuplicateUser() {
        super("username or email is already registered");
    }
}
