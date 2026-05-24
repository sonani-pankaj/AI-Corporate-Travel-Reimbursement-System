package net.aigrama.travel.reimburse.dto.auth;

import java.util.Set;

public record AuthResponse(
    String tokenType,
    String accessToken,
    long accessTokenExpiresInSeconds,
    String refreshToken,
    long refreshTokenExpiresInSeconds,
    String email,
    Set<String> roles
) {
}
