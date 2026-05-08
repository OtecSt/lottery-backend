package ru.mephi.lottery.it;

import org.junit.jupiter.api.Test;
import ru.mephi.lottery.domain.Draw;
import ru.mephi.lottery.domain.Ticket;
import ru.mephi.lottery.exception.ApiException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TicketBuyIT extends BaseIntegrationTest {

    private long admin() {
        authService.ensureAdmin("admin", "admin123");
        return authService.login("admin", "admin123").user().id();
    }

    private Draw activeDraw() {
        long aid = admin();
        Draw d = drawService.create(aid, "T", null,
                new BigDecimal("10"), new BigDecimal("100"), 6, 49);
        return drawService.activate(d.id());
    }

    @Test
    void buy_succeeds_on_active_draw() {
        long uid = authService.register("alice", "secret123").user().id();
        Draw d = activeDraw();
        Ticket t = ticketService.buy(uid, d.id(), List.of(1, 2, 3, 4, 5, 6));
        assertNotNull(t.id());
        assertEquals(uid, t.userId());
        assertEquals(d.id(), t.drawId());
    }

    @Test
    void buy_fails_when_draw_is_not_active() {
        long uid = authService.register("alice", "secret123").user().id();
        long aid = admin();
        Draw d = drawService.create(aid, "T", null,
                new BigDecimal("10"), new BigDecimal("100"), 6, 49);
        ApiException ex = assertThrows(ApiException.class,
                () -> ticketService.buy(uid, d.id(), List.of(1, 2, 3, 4, 5, 6)));
        assertEquals(409, ex.statusCode());
    }

    @Test
    void buy_validates_combination_size() {
        long uid = authService.register("alice", "secret123").user().id();
        Draw d = activeDraw();
        ApiException ex = assertThrows(ApiException.class,
                () -> ticketService.buy(uid, d.id(), List.of(1, 2, 3)));
        assertEquals(400, ex.statusCode());
    }

    @Test
    void buy_validates_range() {
        long uid = authService.register("alice", "secret123").user().id();
        Draw d = activeDraw();
        ApiException ex = assertThrows(ApiException.class,
                () -> ticketService.buy(uid, d.id(), List.of(1, 2, 3, 4, 5, 99)));
        assertEquals(400, ex.statusCode());
    }

    @Test
    void buy_rejects_duplicates() {
        long uid = authService.register("alice", "secret123").user().id();
        Draw d = activeDraw();
        ApiException ex = assertThrows(ApiException.class,
                () -> ticketService.buy(uid, d.id(), List.of(1, 1, 2, 3, 4, 5)));
        assertEquals(400, ex.statusCode());
    }

    @Test
    void getOwned_does_not_leak_foreign_ticket() {
        long alice = authService.register("alice", "secret123").user().id();
        long bob   = authService.register("bob",   "secret123").user().id();
        Draw d = activeDraw();
        Ticket t = ticketService.buy(alice, d.id(), List.of(1, 2, 3, 4, 5, 6));
        ApiException ex = assertThrows(ApiException.class, () -> ticketService.getOwned(bob, t.id()));
        assertEquals(404, ex.statusCode());
    }

    @Test
    void listMine_returns_only_user_tickets() {
        long alice = authService.register("alice", "secret123").user().id();
        long bob   = authService.register("bob",   "secret123").user().id();
        Draw d = activeDraw();
        ticketService.buy(alice, d.id(), List.of(1, 2, 3, 4, 5, 6));
        ticketService.buy(alice, d.id(), List.of(7, 8, 9, 10, 11, 12));
        ticketService.buy(bob,   d.id(), List.of(1, 2, 3, 4, 5, 7));

        assertEquals(2, ticketService.listMine(alice).size());
        assertEquals(1, ticketService.listMine(bob).size());
    }
}
