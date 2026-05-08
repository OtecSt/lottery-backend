package ru.mephi.lottery.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordEncoderTest {

    private final PasswordEncoder encoder = new PasswordEncoder();

    @Test
    void hash_then_match_succeeds() {
        String hash = encoder.hash("super-secret-1");
        assertTrue(encoder.matches("super-secret-1", hash));
    }

    @Test
    void wrong_password_does_not_match() {
        String hash = encoder.hash("super-secret-1");
        assertFalse(encoder.matches("super-secret-2", hash));
    }

    @Test
    void hashes_are_salted_and_unique() {
        String h1 = encoder.hash("same-password");
        String h2 = encoder.hash("same-password");
        assertNotEquals(h1, h2, "BCrypt должен использовать соль — хэши не должны совпадать");
        assertTrue(encoder.matches("same-password", h1));
        assertTrue(encoder.matches("same-password", h2));
    }

    @Test
    void hash_rejects_short_password() {
        assertThrows(IllegalArgumentException.class, () -> encoder.hash("12345"));
    }

    @Test
    void match_returns_false_on_nulls() {
        assertFalse(encoder.matches(null, "$2a$12$abc"));
        assertFalse(encoder.matches("pass", null));
    }
}
