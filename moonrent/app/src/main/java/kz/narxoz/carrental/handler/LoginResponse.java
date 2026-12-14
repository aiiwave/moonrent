package kz.narxoz.carrental.handler;

import io.swagger.v3.oas.annotations.media.Schema;

public record LoginResponse(
        String accessToken,
        @Schema(example = "Bearer") String tokenType,
        @Schema(example = "900") long expiresIn) {

    @Override
    public String toString() {
        return "LoginResponse[tokenType=" + tokenType + ", expiresIn=" + expiresIn + "]";
    }
}
