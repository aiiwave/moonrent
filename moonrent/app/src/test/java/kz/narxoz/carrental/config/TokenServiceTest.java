package kz.narxoz.carrental.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class TokenServiceTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-123";
    private static final JwtConfig CONFIG = new JwtConfig();
    private static final JwtProperties PROPS = new JwtProperties(SECRET, "moonrent");
    private final TokenService service = new TokenService(CONFIG.jwtEncoder(PROPS), PROPS);

    private static JwtDecoder decoder(String secret, String issuer) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withSecretKey(new javax.crypto.spec.SecretKeySpec(secret.getBytes(), "HmacSHA256"))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuer));
        return decoder;
    }

    @Test
    void issuedTokenIsReadBack() {
        IssuedToken issued = service.issue("manager", List.of("MANAGER"));
        Jwt jwt = decoder(SECRET, "moonrent").decode(issued.value());

        assertEquals("manager", jwt.getSubject());
        assertEquals("moonrent", jwt.getClaimAsString("iss"));
        List<String> roles = jwt.getClaimAsStringList("roles");
        assertTrue(roles.contains("MANAGER"));
        assertFalse(roles.stream().anyMatch(r -> r.startsWith("ROLE_")));
        assertTrue(jwt.getExpiresAt().isAfter(Instant.now()));
        assertEquals("HS256", jwt.getHeaders().get("alg"));
    }

    @Test
    void lifetimeIs15Minutes() {
        IssuedToken issued = service.issue("manager", List.of("MANAGER"));
        Jwt jwt = decoder(SECRET, "moonrent").decode(issued.value());
        assertEquals(900, issued.expiresIn());
        assertEquals(900, jwt.getExpiresAt().getEpochSecond() - jwt.getIssuedAt().getEpochSecond());
    }

    @Test
    void tokenCarriesNoPasswordAndOnlyKnownClaims() {
        Jwt jwt = decoder(SECRET, "moonrent").decode(service.issue("manager", List.of("MANAGER")).value());
        assertEquals(java.util.Set.of("iss", "sub", "iat", "exp", "roles"), jwt.getClaims().keySet());
    }

    @Test
    void anotherIssuerIsRejected() {
        String token = service.issue("manager", List.of("MANAGER")).value();
        assertThrows(JwtValidationException.class, () -> decoder(SECRET, "helpdesk").decode(token));
    }

    @Test
    void anotherSecretIsRejected() {
        String token = service.issue("manager", List.of("MANAGER")).value();
        assertThrows(org.springframework.security.oauth2.jwt.BadJwtException.class,
                () -> decoder("another-secret-another-secret-12345", "moonrent").decode(token));
    }

    @Test
    void shortSecretFailsAtStartup() {
        assertThrows(IllegalArgumentException.class, () -> new JwtProperties("secret", "moonrent"));
    }

    @Test
    void missingSecretFailsAtStartup() {
        assertThrows(IllegalArgumentException.class, () -> new JwtProperties(null, "moonrent"));
    }
}
