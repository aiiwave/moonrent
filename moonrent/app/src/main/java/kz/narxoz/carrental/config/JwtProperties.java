package kz.narxoz.carrental.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, String issuer) {

    public static final int MIN_SECRET_LENGTH = 32;

    public JwtProperties {
        if (secret == null || secret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalArgumentException(
                    "app.jwt.secret must be at least " + MIN_SECRET_LENGTH + " characters");
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("app.jwt.issuer must not be blank");
        }
    }

    @Override
    public String toString() {
        return "JwtProperties[issuer=" + issuer + "]";
    }
}
