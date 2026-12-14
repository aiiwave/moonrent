package kz.narxoz.carrental.config;

public record IssuedToken(String value, long expiresIn) {

    @Override
    public String toString() {
        return "IssuedToken[expiresIn=" + expiresIn + "]";
    }
}
