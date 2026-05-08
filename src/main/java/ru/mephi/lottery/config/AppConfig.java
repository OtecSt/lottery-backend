package ru.mephi.lottery.config;

import java.time.Duration;

/**
 * Конфигурация приложения, читаемая из переменных окружения.
 */
public record AppConfig(
        String dbHost,
        int dbPort,
        String dbName,
        String dbUser,
        String dbPassword,
        int appPort,
        String jwtSecret,
        Duration jwtTtl,
        String adminUsername,
        String adminPassword
) {
    public static AppConfig fromEnv() {
        return new AppConfig(
                env("DB_HOST", "localhost"),
                Integer.parseInt(env("DB_PORT", "5432")),
                env("DB_NAME", "lottery"),
                env("DB_USER", "lottery"),
                env("DB_PASSWORD", "lottery"),
                Integer.parseInt(env("APP_PORT", "8080")),
                env("JWT_SECRET", "dev-secret-change-me-please-32+chars"),
                Duration.ofMinutes(Long.parseLong(env("JWT_TTL_MINUTES", "120"))),
                env("ADMIN_USERNAME", "admin"),
                env("ADMIN_PASSWORD", "admin123")
        );
    }

    public String jdbcUrl() {
        return "jdbc:postgresql://" + dbHost + ":" + dbPort + "/" + dbName;
    }

    private static String env(String key, String dflt) {
        String v = System.getenv(key);
        return (v == null || v.isBlank()) ? dflt : v;
    }
}
