package ru.mephi.lottery.security;

import at.favre.lib.crypto.bcrypt.BCrypt;

public class PasswordEncoder {

    private static final int COST = 12;

    public String hash(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < 6) {
            throw new IllegalArgumentException("password must be at least 6 characters");
        }
        return BCrypt.withDefaults().hashToString(COST, rawPassword.toCharArray());
    }

    public boolean matches(String rawPassword, String storedHash) {
        if (rawPassword == null || storedHash == null) return false;
        return BCrypt.verifyer().verify(rawPassword.toCharArray(), storedHash).verified;
    }
}
