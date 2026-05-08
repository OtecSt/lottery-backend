package ru.mephi.lottery.it;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.jdbi.v3.core.Jdbi;
import org.jdbi.v3.postgres.PostgresPlugin;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.mephi.lottery.repository.DrawRepository;
import ru.mephi.lottery.repository.DrawResultRepository;
import ru.mephi.lottery.repository.TicketRepository;
import ru.mephi.lottery.repository.UserRepository;
import ru.mephi.lottery.security.JwtService;
import ru.mephi.lottery.security.PasswordEncoder;
import ru.mephi.lottery.service.AuthService;
import ru.mephi.lottery.service.CombinationGenerator;
import ru.mephi.lottery.service.DrawService;
import ru.mephi.lottery.service.ReportService;
import ru.mephi.lottery.service.TicketService;

import javax.sql.DataSource;
import java.time.Duration;

@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class BaseIntegrationTest {

    @Container
    @SuppressWarnings("resource")
    protected static final PostgreSQLContainer<?> PG = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("lottery")
            .withUsername("lottery")
            .withPassword("lottery");

    protected DataSource dataSource;
    protected Jdbi jdbi;

    protected UserRepository userRepo;
    protected DrawRepository drawRepo;
    protected DrawResultRepository drawResultRepo;
    protected TicketRepository ticketRepo;

    protected PasswordEncoder encoder;
    protected JwtService jwt;
    protected AuthService authService;
    protected DrawService drawService;
    protected TicketService ticketService;
    protected ReportService reportService;

    @BeforeAll
    void initInfrastructure() {
        if (!PG.isRunning()) PG.start();

        HikariConfig hc = new HikariConfig();
        hc.setJdbcUrl(PG.getJdbcUrl());
        hc.setUsername(PG.getUsername());
        hc.setPassword(PG.getPassword());
        hc.setMaximumPoolSize(4);
        dataSource = new HikariDataSource(hc);

        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load()
                .migrate();

        jdbi = Jdbi.create(dataSource).installPlugin(new PostgresPlugin());

        userRepo = new UserRepository();
        drawRepo = new DrawRepository();
        drawResultRepo = new DrawResultRepository();
        ticketRepo = new TicketRepository();

        encoder = new PasswordEncoder();
        jwt = new JwtService("integration-secret-32-chars-min-integration", Duration.ofMinutes(30));

        authService = new AuthService(jdbi, userRepo, encoder, jwt);
        drawService = new DrawService(jdbi, drawRepo, drawResultRepo, ticketRepo, new CombinationGenerator());
        ticketService = new TicketService(jdbi, drawRepo, ticketRepo);
        reportService = new ReportService(jdbi, drawRepo, drawResultRepo, ticketRepo);
    }

    @BeforeEach
    void cleanTables() {
        jdbi.useHandle(h -> h.execute("TRUNCATE tickets, draw_results, draws, users RESTART IDENTITY CASCADE"));
    }
}
