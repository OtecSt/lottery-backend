package ru.mephi.lottery.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.javalin.Javalin;
import io.javalin.json.JavalinJackson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.mephi.lottery.domain.Role;
import ru.mephi.lottery.exception.ApiException;
import ru.mephi.lottery.security.AuthMiddleware;
import ru.mephi.lottery.web.controller.AuthController;
import ru.mephi.lottery.web.controller.DrawController;
import ru.mephi.lottery.web.controller.ReportController;
import ru.mephi.lottery.web.controller.TicketController;
import ru.mephi.lottery.web.dto.Dtos.ErrorResponse;

public class ApiServer {

    private static final Logger log = LoggerFactory.getLogger(ApiServer.class);

    private final int port;
    private final AuthMiddleware authMiddleware;
    private final AuthController authController;
    private final DrawController drawController;
    private final TicketController ticketController;
    private final ReportController reportController;

    public ApiServer(int port,
                     AuthMiddleware authMiddleware,
                     AuthController authController,
                     DrawController drawController,
                     TicketController ticketController,
                     ReportController reportController) {
        this.port = port;
        this.authMiddleware = authMiddleware;
        this.authController = authController;
        this.drawController = drawController;
        this.ticketController = ticketController;
        this.reportController = reportController;
    }

    public Javalin start() {
        ObjectMapper om = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        Javalin app = Javalin.create(cfg -> {
            cfg.jsonMapper(new JavalinJackson(om, true));
            cfg.showJavalinBanner = false;
        });

        // optional auth — кладёт principal, если был валидный токен
        app.before("/api/*", authMiddleware.optional());

        // health
        app.get("/healthz", ctx -> ctx.result("ok"));

        // auth
        app.post("/api/auth/register", authController::register);
        app.post("/api/auth/login", authController::login);

        // draws — public
        app.get("/api/draws", drawController::list);
        app.get("/api/draws/active", drawController::listActive);
        app.get("/api/draws/history", drawController::history);
        app.get("/api/draws/{id}", drawController::getOne);
        app.get("/api/draws/{id}/result", drawController::getResult);

        // draws — admin
        app.post("/api/draws", ctx -> {
            AuthMiddleware.requireRole(ctx, Role.ADMIN);
            drawController.create(ctx);
        });
        app.post("/api/draws/{id}/activate", ctx -> {
            AuthMiddleware.requireRole(ctx, Role.ADMIN);
            drawController.activate(ctx);
        });
        app.post("/api/draws/{id}/close", ctx -> {
            AuthMiddleware.requireRole(ctx, Role.ADMIN);
            drawController.close(ctx);
        });
        app.post("/api/draws/{id}/cancel", ctx -> {
            AuthMiddleware.requireRole(ctx, Role.ADMIN);
            drawController.cancel(ctx);
        });
        app.get("/api/draws/{id}/tickets", ctx -> {
            AuthMiddleware.requireRole(ctx, Role.ADMIN);
            drawController.listTickets(ctx);
        });

        // tickets
        app.post("/api/draws/{id}/tickets", ctx -> {
            AuthMiddleware.requireRole(ctx, Role.USER, Role.ADMIN);
            drawController.buyTicket(ctx);
        });
        app.get("/api/tickets/me", ctx -> {
            AuthMiddleware.requireRole(ctx, Role.USER, Role.ADMIN);
            ticketController.listMine(ctx);
        });
        app.get("/api/tickets/{id}", ctx -> {
            AuthMiddleware.requireRole(ctx, Role.USER, Role.ADMIN);
            ticketController.getOne(ctx);
        });

        // reports
        app.get("/api/reports/draws.json", ctx -> {
            AuthMiddleware.requireRole(ctx, Role.ADMIN);
            reportController.drawsJson(ctx);
        });
        app.get("/api/reports/draws.csv", ctx -> {
            AuthMiddleware.requireRole(ctx, Role.ADMIN);
            reportController.drawsCsv(ctx);
        });

        // global error handling
        app.exception(ApiException.class, (ex, ctx) -> {
            ctx.status(ex.statusCode())
               .json(ErrorResponse.of(ex.statusCode(), ex.getMessage()));
        });
        app.exception(IllegalArgumentException.class, (ex, ctx) -> {
            ctx.status(400).json(ErrorResponse.of(400, ex.getMessage()));
        });
        app.exception(Exception.class, (ex, ctx) -> {
            log.error("Unhandled exception on {} {}", ctx.method(), ctx.path(), ex);
            ctx.status(500).json(ErrorResponse.of(500, "internal server error"));
        });

        app.start(port);
        log.info("Lottery backend started on port {}", port);
        return app;
    }
}
