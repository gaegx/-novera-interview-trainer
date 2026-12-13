package dev.novera.trainer.security.auth;

public record UserAccount(long id, String email, String passwordHash, String role) {
}
