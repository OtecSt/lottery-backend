package ru.mephi.lottery.web.controller;

import io.javalin.http.Context;
import ru.mephi.lottery.domain.Role;
import ru.mephi.lottery.exception.ApiException;
import ru.mephi.lottery.security.AuthMiddleware;
import ru.mephi.lottery.service.TicketService;
import ru.mephi.lottery.web.dto.Dtos.TicketResponse;

public class TicketController {

    private final TicketService tickets;

    public TicketController(TicketService tickets) { this.tickets = tickets; }

    public void listMine(Context ctx) {
        var principal = AuthMiddleware.principal(ctx);
        ctx.json(tickets.listMine(principal.userId()).stream().map(TicketResponse::of).toList());
    }

    public void getOne(Context ctx) {
        var principal = AuthMiddleware.principal(ctx);
        long id;
        try { id = Long.parseLong(ctx.pathParam("id")); }
        catch (NumberFormatException e) { throw new ApiException(400, "invalid id"); }

        var t = principal.role() == Role.ADMIN
                ? tickets.getAdmin(id)
                : tickets.getOwned(principal.userId(), id);
        ctx.json(TicketResponse.of(t));
    }
}
