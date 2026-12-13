package dev.novera.trainer.javacore.equals;

import java.util.Objects;

/** Mutable profile. Do not use instances of this class as {@link java.util.HashMap} keys. */
public final class Profile {
    private String email;

    public Profile(String email) {
        this.email = Objects.requireNonNull(email, "email");
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = Objects.requireNonNull(email, "email");
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Profile profile)) {
            return false;
        }
        return email.equals(profile.email);
    }

    @Override
    public int hashCode() {
        return email.hashCode();
    }
}
