package ru.mephi.lottery.it;

import org.junit.jupiter.api.Test;
import ru.mephi.lottery.domain.Draw;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReportServiceIT extends BaseIntegrationTest {

    private long admin() {
        authService.ensureAdmin("admin", "admin123");
        return authService.login("admin", "admin123").user().id();
    }

    @Test
    void csv_report_has_header_and_row_per_draw() {
        long aid = admin();
        long uid = authService.register("alice", "secret123").user().id();

        Draw d = drawService.create(aid, "Csv test", null,
                new BigDecimal("10"), new BigDecimal("100"), 6, 49);
        drawService.activate(d.id());
        ticketService.buy(uid, d.id(), List.of(1, 2, 3, 4, 5, 6));
        drawService.close(d.id());

        String csv = reportService.drawsReportCsv();
        String[] lines = csv.split("\n");
        assertTrue(lines.length >= 2, "expected header + at least one row, got: " + lines.length);
        assertTrue(lines[0].startsWith("id,title,status,"), "unexpected header: " + lines[0]);
        assertTrue(csv.contains("Csv test"), "draw title missing in csv");
    }

    @Test
    void json_report_reflects_draw_status_and_winner_count() {
        long aid = admin();
        long uid = authService.register("alice", "secret123").user().id();

        Draw d = drawService.create(aid, "Json test", null,
                new BigDecimal("10"), new BigDecimal("100"), 6, 49);
        drawService.activate(d.id());
        ticketService.buy(uid, d.id(), List.of(1, 2, 3, 4, 5, 6));
        var outcome = drawService.close(d.id());

        var rows = reportService.drawsReport();
        assertEquals(1, rows.size());
        var row = rows.get(0);
        assertEquals(d.id(), row.id());
        assertEquals("COMPLETED", row.status());
        assertEquals(1, row.totalTickets());
        assertEquals(outcome.totalWinners(), row.totalWinners());
    }
}
