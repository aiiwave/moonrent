package kz.narxoz.carrental.domain;

public class UserNotFound extends RuntimeException {

    public UserNotFound(String who) {
        super("user not found: " + who);
    }
}
