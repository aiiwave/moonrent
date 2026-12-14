package kz.narxoz.carrental.persistence;

import kz.narxoz.carrental.domain.AppUser;

public record UserCredentials(AppUser user, String passwordHash) {

    @Override
    public String toString() {
        return "UserCredentials[username=" + user.username() + "]";
    }
}
