package dev.novera.trainer.javacore.equals;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Упражнение 01 «equals, hashCode и изменяемый ключ».
 * Каталог запоминает email на момент put: следующий setEmail не теряет запись.
 * Реализуйте {@code put}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl java-core test -Dtest=MoneyAndDirectoryTest}.
 *
 * Stores a display name under the email captured at {@code put} time.
 * Later mutations of the {@link Profile} must not move or lose the entry.
 */
public final class ProfileDirectory {
    private final Map<String, String> namesByEmail = new HashMap<>();

    public void put(Profile profile, String displayName) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        namesByEmail.put(profile.getEmail(), displayName);
    }

    public Optional<String> findByEmail(String email) {
        return Optional.ofNullable(namesByEmail.get(email));
    }
}
