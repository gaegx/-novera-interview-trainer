package dev.novera.trainer.security.auth;

public record TokenPair(String accessToken, String refreshToken, long expiresInSeconds) {
}
