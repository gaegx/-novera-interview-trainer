package dev.novera.trainer.security.auth;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

@Component
public class UserDirectory {
    private final Map<String, UserAccount> byEmail;

    public UserDirectory(PasswordEncoder passwordEncoder) {
        String hash = passwordEncoder.encode("password");
        byEmail = Map.of(
                "ada@novera.dev", new UserAccount(1L, "ada@novera.dev", hash, "USER"),
                "ben@novera.dev", new UserAccount(2L, "ben@novera.dev", hash, "USER"),
                "admin@novera.dev", new UserAccount(3L, "admin@novera.dev", hash, "ADMIN"));
    }

    public Optional<UserAccount> authenticate(String email, String rawPassword, PasswordEncoder encoder) {
        UserAccount account = byEmail.get(email);
        if (account == null || !encoder.matches(rawPassword, account.passwordHash())) {
            return Optional.empty();
        }
        return Optional.of(account);
    }

    public UserAccount require(String email) {
        UserAccount account = byEmail.get(email);
        if (account == null) {
            throw new IllegalArgumentException(email);
        }
        return account;
    }
}
