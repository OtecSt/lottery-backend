package ru.mephi.lottery.web.controller;

import io.javalin.http.Context;
import ru.mephi.lottery.domain.DrawStatus;
import ru.mephi.lottery.exception.ApiException;
import ru.mephi.lottery.security.AuthMiddleware;
import ru.mephi.lottery.service.DrawService;
import ru.mephi.lottery.service.TicketService;
import ru.mephi.lottery.web.dto.Dtos.*;

import java.math.BigDecimal;
import java.util.List;

public class DrawController {

    private final DrawService drawService;
    private final TicketService ticketService;

    public DrawController(DrawService drawService, TicketService ticketService) {
        this.drawService = drawService;
        this.ticketService = ticketService;
    }

    public void list(Context ctx) {
        String statusParam = ctx.queryParam("status");
        List<DrawResponse> resp;
        if (statusParam == null) {
            resp = drawService.listAll().stream().map(DrawResponse::of).toList();
        } else {
            DrawStatus s;
            try { s = DrawStatus.valueOf(statusParam.toUpperCase()); }
            catch (IllegalArgumentException e) { throw new ApiException(400, "unknown status: " + statusParam); }
            resp = drawService.listByStatus(s).stream().map(DrawResponse::of).toList();
        }
        ctx.json(resp);
    }

    public void listActive(Context ctx) {
        ctx.json(drawService.listActive().stream().map(DrawResponse::of).toList());
    }

    public void history(Context ctx) {
        ctx.json(drawService.listHistory().stream().map(DrawResponse::of).toList());
    }

    public void getOne(Context ctx) {
        long id = pathLong(ctx);
        ctx.json(DrawResponse.of(drawService.get(id)));
    }

    public void getResult(Context ctx) {
        long id = pathLong(ctx);
        var result = drawService.getResult(id)
                .orElseThrow(() -> new ApiException(404, "result not available yet"));
        ctx.json(DrawResultResponse.of(result));
    }

    public void create(Context ctx) {
        var principal = AuthMiddleware.principal(ctx);
        CreateDrawRequest body;
        try { body = ctx.bodyAsClass(CreateDrawRequest.class); }
        catch (Exception e) { throw new ApiException(400, "invalid request body"); }

        if (body.combinationSize() == null || body.maxNumber() == null) {
            throw new ApiException(400, "combinationSize and maxNumber are required");
        }
        var draw = drawService.create(
                principal.userId(),
                body.title(),
                body.description(),
                body.ticketPrice() == null ? BigDecimal.ZERO : body.ticketPrice(),
                body.prizePerWinner() == null ? BigDecimal.ZERO : body.prizePerWinner(),
                body.combinationSize(),
                body.maxNumber()
        );
        ctx.status(201).json(DrawResponse.of(draw));
    }

    public void activate(Context ctx) {
        long id = pathLong(ctx);
        ctx.json(DrawResponse.of(drawService.activate(id)));
    }

    public void close(Context ctx) {
        long id = pathLong(ctx);
        var outcome = drawService.close(id);
        ctx.json(new CloseDrawResponse(
                DrawResponse.of(outcome.draw()),
                DrawResultResponse.of(outcome.result()),
                outcome.totalTickets(),
                outcome.totalWinners()
        ));
    }

    public void cancel(Context ctx) {
        long id = pathLong(ctx);
        ctx.json(DrawResponse.of(drawService.cancel(id)));
    }

    public void listTickets(Context ctx) {
        long id = pathLong(ctx);
        ctx.json(ticketService.listByDraw(id).stream().map(TicketResponse::of).toList());
    }

    public void buyTicket(Context ctx) {
        var principal = AuthMiddleware.principal(ctx);
        long drawId = pathLong(ctx);
        BuyTicketRequest body;
        try { body = ctx.bodyAsClass(BuyTicketRequest.class); }
        catch (Exception e) { throw new ApiException(400, "invalid request body"); }
        var ticket = ticketService.buy(principal.userId(), drawId, body.numbers());
        ctx.status(201).json(TicketResponse.of(ticket));
    }

    private long pathLong(Context ctx) {
        try { return Long.parseLong(ctx.pathParam("id")); }
        catch (NumberFormatException e) { throw new ApiException(400, "invalid id"); }
    }
}
