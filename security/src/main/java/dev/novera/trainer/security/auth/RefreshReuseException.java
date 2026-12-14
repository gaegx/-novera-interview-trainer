package dev.novera.trainer.security.auth;

public class RefreshReuseException extends RuntimeException {
    public RefreshReuseException(String familyId) {
        super(familyId);
    }
}
