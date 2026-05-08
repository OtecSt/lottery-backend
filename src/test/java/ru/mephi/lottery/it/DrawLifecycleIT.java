package ru.mephi.lottery.it;

import org.junit.jupiter.api.Test;
import ru.mephi.lottery.domain.Draw;
import ru.mephi.lottery.domain.DrawStatus;
import ru.mephi.lottery.domain.Ticket;
import ru.mephi.lottery.domain.TicketStatus;
import ru.mephi.lottery.exception.ApiException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DrawLifecycleIT extends BaseIntegrationTest {

    private long createAdmin() {
        authService.ensureAdmin("admin", "admin123");
        return authService.login("admin", "admin123").user().id();
    }

    private long createUser(String name) {
        return authService.register(name, "secret123").user().id();
    }

    private Draw newDraw(long adminId) {
        return drawService.create(adminId, "Smoke", "6 of 49",
                new BigDecimal("100.00"), new BigDecimal("1000000.00"), 6, 49);
    }

    @Test
    void created_draw_starts_in_CREATED_status() {
        long admin = createAdmin();
        Draw d = newDraw(admin);
        assertEquals(DrawStatus.CREATED, d.status());
        assertNotNull(d.createdAt());
    }

    @Test
    void activate_then_close_completes_full_lifecycle() {
        long admin = createAdmin();
        long user = createUser("alice");
        Draw d = newDraw(admin);

        Draw activated = drawService.activate(d.id());
        assertEquals(DrawStatus.ACTIVE, activated.status());
        assertNotNull(activated.activatedAt());

        Ticket t = ticketService.buy(user, d.id(), List.of(1, 2, 3, 4, 5, 6));
        assertEquals(TicketStatus.PENDING_RESULT, t.status());

        var outcome = drawService.close(d.id());
        assertEquals(DrawStatus.COMPLETED, outcome.draw().status());
        assertNotNull(outcome.draw().closedAt());
        assertNotNull(outcome.draw().completedAt());
        assertEquals(6, outcome.result().winningNumbers().size());
        assertEquals(1, outcome.totalTickets());

        Ticket resolved = ticketService.getOwned(user, t.id());
        assertNotEquals(TicketStatus.PENDING_RESULT, resolved.status());
        assertTrue(resolved.status() == TicketStatus.WIN || resolved.status() == TicketStatus.LOSE);
        assertNotNull(resolved.resolvedAt());
    }

    @Test
    void cannot_activate_non_CREATED_draw() {
        long admin = createAdmin();
        Draw d = newDraw(admin);
        drawService.activate(d.id());
        ApiException ex = assertThrows(ApiException.class, () -> drawService.activate(d.id()));
        assertEquals(409, ex.statusCode());
    }

    @Test
    void cannot_close_non_ACTIVE_draw() {
        long admin = createAdmin();
        Draw d = newDraw(admin);
        ApiException ex = assertThrows(ApiException.class, () -> drawService.close(d.id()));
        assertEquals(409, ex.statusCode());
    }

    @Test
    void cancel_propagates_to_pending_tickets() {
        long admin = createAdmin();
        long user = createUser("alice");
        Draw d = newDraw(admin);
        drawService.activate(d.id());

        Ticket t1 = ticketService.buy(user, d.id(), List.of(1, 2, 3, 4, 5, 6));
        Ticket t2 = ticketService.buy(user, d.id(), List.of(7, 8, 9, 10, 11, 12));

        Draw cancelled = drawService.cancel(d.id());
        assertEquals(DrawStatus.CANCELLED, cancelled.status());
        assertNotNull(cancelled.cancelledAt());

        for (long id : new long[]{t1.id(), t2.id()}) {
            Ticket t = ticketService.getOwned(user, id);
            assertEquals(TicketStatus.CANCELLED, t.status());
            assertNotNull(t.resolvedAt());
        }
    }

    @Test
    void cannot_cancel_completed_draw() {
        long admin = createAdmin();
        Draw d = newDraw(admin);
        drawService.activate(d.id());
        drawService.close(d.id());
        ApiException ex = assertThrows(ApiException.class, () -> drawService.cancel(d.id()));
        assertEquals(409, ex.statusCode());
    }

    @Test
    void history_contains_completed_and_cancelled() {
        long admin = createAdmin();
        Draw d1 = newDraw(admin);
        drawService.activate(d1.id());
        drawService.close(d1.id());

        Draw d2 = newDraw(admin);
        drawService.activate(d2.id());
        drawService.cancel(d2.id());

        Draw d3 = newDraw(admin); // CREATED, не должно попадать
        assertNotNull(d3);

        List<Long> ids = drawService.listHistory().stream().map(Draw::id).toList();
        assertTrue(ids.contains(d1.id()));
        assertTrue(ids.contains(d2.id()));
        assertFalse(ids.contains(d3.id()));
    }

    @Test
    void create_validates_inputs() {
        long admin = createAdmin();
        // combinationSize > maxNumber
        assertEquals(400, assertThrows(ApiException.class, () -> drawService.create(
                admin, "x", null, BigDecimal.ZERO, BigDecimal.ZERO, 50, 49)).statusCode());
        // empty title
        assertEquals(400, assertThrows(ApiException.class, () -> drawService.create(
                admin, " ", null, BigDecimal.ZERO, BigDecimal.ZERO, 6, 49)).statusCode());
        // negative price
        assertEquals(400, assertThrows(ApiException.class, () -> drawService.create(
                admin, "x", null, new BigDecimal("-1"), BigDecimal.ZERO, 6, 49)).statusCode());
    }
}
