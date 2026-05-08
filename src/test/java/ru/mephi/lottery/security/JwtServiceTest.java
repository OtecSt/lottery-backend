package ru.mephi.lottery.security;

import com.auth0.jwt.exceptions.JWTVerificationException;
import org.junit.jupiter.api.Test;
import ru.mephi.lottery.domain.Role;
import ru.mephi.lottery.domain.User;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private final JwtService jwt = new JwtService("test-secret-32-chars-min-test-secret", Duration.ofMinutes(5));

    private User sampleUser() {
        return new User(42L, "alice", "$2a$12$x", Role.USER, Instant.now());
    }

    @Test
    void issue_then_verify_returns_principal() {
        String token = jwt.issue(sampleUser());
        JwtService.Principal p = jwt.verify(token);
        assertEquals(42L, p.userId());
        assertEquals("alice", p.username());
        assertEquals(Role.USER, p.role());
    }

    @Test
    void verify_rejects_garbage_token() {
        assertThrows(JWTVerificationException.class, () -> jwt.verify("not-a-jwt"));
    }

    @Test
    void verify_rejects_token_signed_by_other_secret() {
        JwtService other = new JwtService("OTHER-secret-32-chars-min-OTHER-secret", Duration.ofMinutes(5));
        String token = other.issue(sampleUser());
        assertThrows(JWTVerificationException.class, () -> jwt.verify(token));
    }

    @Test
    void rejects_short_secret() {
        assertThrows(IllegalArgumentException.class,
                () -> new JwtService("short", Duration.ofMinutes(5)));
    }

    @Test
    void verify_rejects_expired_token() throws InterruptedException {
        JwtService shortLived = new JwtService("test-secret-32-chars-min-test-secret", Duration.ofMillis(1));
        String token = shortLived.issue(sampleUser());
        Thread.sleep(50);
        assertThrows(JWTVerificationException.class, () -> shortLived.verify(token));
    }
}
