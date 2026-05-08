package ru.mephi.lottery.repository;

import org.jdbi.v3.core.Handle;
import ru.mephi.lottery.domain.Role;
import ru.mephi.lottery.domain.User;

import java.util.List;
import java.util.Optional;

public class UserRepository {

    public Optional<User> findByUsername(Handle h, String username) {
        return h.createQuery("SELECT * FROM users WHERE username = :username")
                .bind("username", username)
                .map(RowMappers.user())
                .findOne();
    }

    public Optional<User> findById(Handle h, long id) {
        return h.createQuery("SELECT * FROM users WHERE id = :id")
                .bind("id", id)
                .map(RowMappers.user())
                .findOne();
    }

    public List<User> findAll(Handle h) {
        return h.createQuery("SELECT * FROM users ORDER BY id")
                .map(RowMappers.user())
                .list();
    }

    public long create(Handle h, String username, String passwordHash, Role role) {
        return h.createUpdate("""
                INSERT INTO users(username, password_hash, role)
                VALUES (:username, :password_hash, :role)
                """)
                .bind("username", username)
                .bind("password_hash", passwordHash)
                .bind("role", role.name())
                .executeAndReturnGeneratedKeys("id")
                .mapTo(Long.class)
                .one();
    }

    public boolean existsByUsername(Handle h, String username) {
        return h.createQuery("SELECT 1 FROM users WHERE username = :username")
                .bind("username", username)
                .mapTo(Integer.class)
                .findOne()
                .isPresent();
    }
}
