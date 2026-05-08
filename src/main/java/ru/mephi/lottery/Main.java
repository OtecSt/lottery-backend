package ru.mephi.lottery;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.jdbi.v3.core.Jdbi;
import org.jdbi.v3.postgres.PostgresPlugin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.mephi.lottery.config.AppConfig;
import ru.mephi.lottery.repository.DrawRepository;
import ru.mephi.lottery.repository.DrawResultRepository;
import ru.mephi.lottery.repository.TicketRepository;
import ru.mephi.lottery.repository.UserRepository;
import ru.mephi.lottery.security.AuthMiddleware;
import ru.mephi.lottery.security.JwtService;
import ru.mephi.lottery.security.PasswordEncoder;
import ru.mephi.lottery.service.AuthService;
import ru.mephi.lottery.service.CombinationGenerator;
import ru.mephi.lottery.service.DrawService;
import ru.mephi.lottery.service.ReportService;
import ru.mephi.lottery.service.TicketService;
import ru.mephi.lottery.web.ApiServer;
import ru.mephi.lottery.web.controller.AuthController;
import ru.mephi.lottery.web.controller.DrawController;
import ru.mephi.lottery.web.controller.ReportController;
import ru.mephi.lottery.web.controller.TicketController;

import javax.sql.DataSource;

public final class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        AppConfig cfg = AppConfig.fromEnv();
        log.info("Starting lottery-backend, db={}@{}:{}/{}", cfg.dbUser(), cfg.dbHost(), cfg.dbPort(), cfg.dbName());

        DataSource ds = buildDataSource(cfg);
        runMigrations(ds);

        Jdbi jdbi = Jdbi.create(ds).installPlugin(new PostgresPlugin());

        // repositories
        UserRepository userRepo = new UserRepository();
        DrawRepository drawRepo = new DrawRepository();
        DrawResultRepository drawResultRepo = new DrawResultRepository();
        TicketRepository ticketRepo = new TicketRepository();

        // security
        PasswordEncoder encoder = new PasswordEncoder();
        JwtService jwt = new JwtService(cfg.jwtSecret(), cfg.jwtTtl());
        AuthMiddleware authMw = new AuthMiddleware(jwt);

        // services
        AuthService authService = new AuthService(jdbi, userRepo, encoder, jwt);
        CombinationGenerator gen = new CombinationGenerator();
        DrawService drawService = new DrawService(jdbi, drawRepo, drawResultRepo, ticketRepo, gen);
        TicketService ticketService = new TicketService(jdbi, drawRepo, ticketRepo);
        ReportService reportService = new ReportService(jdbi, drawRepo, drawResultRepo, ticketRepo);

        authService.ensureAdmin(cfg.adminUsername(), cfg.adminPassword());
        log.info("Admin user '{}' ensured", cfg.adminUsername());

        // controllers
        AuthController authController = new AuthController(authService);
        DrawController drawController = new DrawController(drawService, ticketService);
        TicketController ticketController = new TicketController(ticketService);
        ReportController reportController = new ReportController(reportService);

        ApiServer server = new ApiServer(cfg.appPort(), authMw, authController, drawController, ticketController, reportController);
        var app = server.start();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutting down...");
            try { app.stop(); } catch (Exception ignored) {}
            if (ds instanceof HikariDataSource hd) hd.close();
        }, "shutdown-hook"));
    }

    private static DataSource buildDataSource(AppConfig cfg) {
        HikariConfig hc = new HikariConfig();
        hc.setJdbcUrl(cfg.jdbcUrl());
        hc.setUsername(cfg.dbUser());
        hc.setPassword(cfg.dbPassword());
        hc.setMaximumPoolSize(10);
        hc.setMinimumIdle(2);
        hc.setPoolName("lottery-pool");
        hc.setConnectionTimeout(10_000);
        return new HikariDataSource(hc);
    }

    private static void runMigrations(DataSource ds) {
        Flyway flyway = Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .load();
        flyway.migrate();
        log.info("Flyway migrations applied");
    }

    private Main() {}
}
