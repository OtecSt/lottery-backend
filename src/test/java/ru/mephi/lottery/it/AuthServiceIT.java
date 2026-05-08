package ru.mephi.lottery.it;

import org.junit.jupiter.api.Test;
import ru.mephi.lottery.domain.Role;
import ru.mephi.lottery.exception.ApiException;
import ru.mephi.lottery.service.AuthService;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceIT extends BaseIntegrationTest {

    @Test
    void register_creates_user_and_returns_token() {
        AuthService.AuthResult r = authService.register("alice", "secret123");
        assertNotNull(r.token());
        assertEquals("alice", r.user().username());
        assertEquals(Role.USER, r.user().role());
    }

    @Test
    void duplicate_register_yields_409() {
        authService.register("bob", "secret123");
        ApiException ex = assertThrows(ApiException.class,
                () -> authService.register("bob", "secret123"));
        assertEquals(409, ex.statusCode());
    }

    @Test
    void login_with_correct_password_succeeds() {
        authService.register("carol", "secret123");
        AuthService.AuthResult r = authService.login("carol", "secret123");
        assertEquals("carol", r.user().username());
        assertNotNull(jwt.verify(r.token()));
    }

    @Test
    void login_with_wrong_password_yields_401() {
        authService.register("dave", "secret123");
        ApiException ex = assertThrows(ApiException.class,
                () -> authService.login("dave", "WRONG"));
        assertEquals(401, ex.statusCode());
    }

    @Test
    void login_for_unknown_user_yields_401() {
        ApiException ex = assertThrows(ApiException.class,
                () -> authService.login("ghost", "any"));
        assertEquals(401, ex.statusCode());
    }

    @Test
    void register_validates_username_and_password_length() {
        assertEquals(400, assertThrows(ApiException.class,
                () -> authService.register("ab", "secret123")).statusCode());
        assertEquals(400, assertThrows(ApiException.class,
                () -> authService.register("with space", "secret123")).statusCode());
        assertEquals(400, assertThrows(ApiException.class,
                () -> authService.register("alice", "12345")).statusCode());
    }

    @Test
    void ensureAdmin_is_idempotent_and_creates_admin_role() {
        authService.ensureAdmin("admin", "admin123");
        authService.ensureAdmin("admin", "admin123");
        AuthService.AuthResult login = authService.login("admin", "admin123");
        assertEquals(Role.ADMIN, login.user().role());
    }
}
