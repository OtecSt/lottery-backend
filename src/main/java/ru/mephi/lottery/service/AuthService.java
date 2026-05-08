package ru.mephi.lottery.service;

import org.jdbi.v3.core.Jdbi;
import ru.mephi.lottery.domain.Role;
import ru.mephi.lottery.domain.User;
import ru.mephi.lottery.exception.ApiException;
import ru.mephi.lottery.repository.UserRepository;
import ru.mephi.lottery.security.JwtService;
import ru.mephi.lottery.security.PasswordEncoder;

public class AuthService {

    private final Jdbi jdbi;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthService(Jdbi jdbi, UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.jdbi = jdbi;
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    public AuthResult register(String username, String password) {
        validate(username, password);
        User created = jdbi.inTransaction(h -> {
            if (users.existsByUsername(h, username)) {
                throw new ApiException(409, "username already exists");
            }
            String hash = encoder.hash(password);
            long id = users.create(h, username, hash, Role.USER);
            return users.findById(h, id).orElseThrow();
        });
        return new AuthResult(jwt.issue(created), created);
    }

    public AuthResult login(String username, String password) {
        if (username == null || password == null) {
            throw new ApiException(400, "username and password are required");
        }
        User user = jdbi.withHandle(h -> users.findByUsername(h, username))
                .orElseThrow(() -> new ApiException(401, "invalid credentials"));
        if (!encoder.matches(password, user.passwordHash())) {
            throw new ApiException(401, "invalid credentials");
        }
        return new AuthResult(jwt.issue(user), user);
    }

    /** Идемпотентное создание администратора при старте приложения. */
    public void ensureAdmin(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) return;
        jdbi.useTransaction(h -> {
            if (users.existsByUsername(h, username)) return;
            users.create(h, username, encoder.hash(password), Role.ADMIN);
        });
    }

    private void validate(String username, String password) {
        if (username == null || username.length() < 3 || username.length() > 64) {
            throw new ApiException(400, "username length must be 3..64");
        }
        if (!username.matches("[A-Za-z0-9_.-]+")) {
            throw new ApiException(400, "username contains illegal characters");
        }
        if (password == null || password.length() < 6 || password.length() > 100) {
            throw new ApiException(400, "password length must be 6..100");
        }
    }

    public record AuthResult(String token, User user) {}
}
