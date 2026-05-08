package ru.mephi.lottery.service;

import org.jdbi.v3.core.Jdbi;
import ru.mephi.lottery.domain.Draw;
import ru.mephi.lottery.domain.DrawResult;
import ru.mephi.lottery.repository.DrawRepository;
import ru.mephi.lottery.repository.DrawResultRepository;
import ru.mephi.lottery.repository.TicketRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * Отчёт по тиражам — для бонусных баллов.
 */
public class ReportService {

    private final Jdbi jdbi;
    private final DrawRepository draws;
    private final DrawResultRepository results;
    private final TicketRepository tickets;

    public ReportService(Jdbi jdbi, DrawRepository draws, DrawResultRepository results, TicketRepository tickets) {
        this.jdbi = jdbi;
        this.draws = draws;
        this.results = results;
        this.tickets = tickets;
    }

    public List<DrawReportRow> drawsReport() {
        return jdbi.withHandle(h -> {
            List<Draw> all = draws.findAll(h);
            List<DrawReportRow> rows = new ArrayList<>(all.size());
            for (Draw d : all) {
                int total = tickets.countByDraw(h, d.id());
                int winners = results.findByDrawId(h, d.id()).map(DrawResult::totalWinners).orElse(0);
                List<Integer> winNums = results.findByDrawId(h, d.id()).map(DrawResult::winningNumbers).orElse(List.of());
                rows.add(new DrawReportRow(
                        d.id(),
                        d.title(),
                        d.status().name(),
                        d.ticketPrice(),
                        d.prizePerWinner(),
                        d.combinationSize(),
                        d.maxNumber(),
                        total,
                        winners,
                        winNums,
                        d.createdAt(),
                        d.completedAt(),
                        d.cancelledAt()
                ));
            }
            return rows;
        });
    }

    public String drawsReportCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("id,title,status,ticket_price,prize_per_winner,combination_size,max_number,total_tickets,total_winners,winning_numbers,created_at,completed_at,cancelled_at\n");
        for (DrawReportRow r : drawsReport()) {
            sb.append(r.id()).append(',')
              .append(csv(r.title())).append(',')
              .append(r.status()).append(',')
              .append(r.ticketPrice()).append(',')
              .append(r.prizePerWinner()).append(',')
              .append(r.combinationSize()).append(',')
              .append(r.maxNumber()).append(',')
              .append(r.totalTickets()).append(',')
              .append(r.totalWinners()).append(',')
              .append(csv(r.winningNumbers().toString())).append(',')
              .append(nullSafe(r.createdAt())).append(',')
              .append(nullSafe(r.completedAt())).append(',')
              .append(nullSafe(r.cancelledAt())).append('\n');
        }
        return sb.toString();
    }

    private static String csv(String s) {
        if (s == null) return "";
        boolean quote = s.contains(",") || s.contains("\"") || s.contains("\n");
        String escaped = s.replace("\"", "\"\"");
        return quote ? "\"" + escaped + "\"" : escaped;
    }

    private static String nullSafe(Object o) { return o == null ? "" : o.toString(); }

    public record DrawReportRow(
            long id,
            String title,
            String status,
            java.math.BigDecimal ticketPrice,
            java.math.BigDecimal prizePerWinner,
            int combinationSize,
            int maxNumber,
            int totalTickets,
            int totalWinners,
            List<Integer> winningNumbers,
            java.time.Instant createdAt,
            java.time.Instant completedAt,
            java.time.Instant cancelledAt
    ) {}
}
