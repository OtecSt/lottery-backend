package ru.mephi.lottery.web.dto;

import ru.mephi.lottery.domain.*;
import ru.mephi.lottery.service.ReportService;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class Dtos {

    private Dtos() {}

    // ---------- requests ----------

    public record AuthRequest(String username, String password) {}

    public record CreateDrawRequest(
            String title,
            String description,
            BigDecimal ticketPrice,
            BigDecimal prizePerWinner,
            Integer combinationSize,
            Integer maxNumber
    ) {}

    public record BuyTicketRequest(List<Integer> numbers) {}

    // ---------- responses ----------

    public record AuthResponse(String token, UserResponse user) {
        public static AuthResponse of(String token, User user) {
            return new AuthResponse(token, UserResponse.of(user));
        }
    }

    public record UserResponse(long id, String username, Role role, Instant createdAt) {
        public static UserResponse of(User u) {
            return new UserResponse(u.id(), u.username(), u.role(), u.createdAt());
        }
    }

    public record DrawResponse(
            long id,
            String title,
            String description,
            BigDecimal ticketPrice,
            BigDecimal prizePerWinner,
            int combinationSize,
            int maxNumber,
            DrawStatus status,
            long createdBy,
            Instant createdAt,
            Instant activatedAt,
            Instant closedAt,
            Instant completedAt,
            Instant cancelledAt
    ) {
        public static DrawResponse of(Draw d) {
            return new DrawResponse(d.id(), d.title(), d.description(), d.ticketPrice(),
                    d.prizePerWinner(), d.combinationSize(), d.maxNumber(), d.status(),
                    d.createdBy(), d.createdAt(), d.activatedAt(), d.closedAt(),
                    d.completedAt(), d.cancelledAt());
        }
    }

    public record DrawResultResponse(
            long drawId,
            List<Integer> winningNumbers,
            Instant generatedAt,
            int totalTickets,
            int totalWinners
    ) {
        public static DrawResultResponse of(DrawResult r) {
            return new DrawResultResponse(r.drawId(), r.winningNumbers(), r.generatedAt(),
                    r.totalTickets(), r.totalWinners());
        }
    }

    public record TicketResponse(
            long id,
            long drawId,
            long userId,
            List<Integer> numbers,
            TicketStatus status,
            BigDecimal prize,
            Instant purchasedAt,
            Instant resolvedAt
    ) {
        public static TicketResponse of(Ticket t) {
            return new TicketResponse(t.id(), t.drawId(), t.userId(), t.numbers(),
                    t.status(), t.prize(), t.purchasedAt(), t.resolvedAt());
        }
    }

    public record CloseDrawResponse(
            DrawResponse draw,
            DrawResultResponse result,
            int totalTickets,
            int totalWinners
    ) {}

    public record ErrorResponse(int status, String message, Instant timestamp) {
        public static ErrorResponse of(int s, String msg) {
            return new ErrorResponse(s, msg, Instant.now());
        }
    }

    public record DrawReportRowResponse(
            long id,
            String title,
            String status,
            BigDecimal ticketPrice,
            BigDecimal prizePerWinner,
            int combinationSize,
            int maxNumber,
            int totalTickets,
            int totalWinners,
            List<Integer> winningNumbers,
            Instant createdAt,
            Instant completedAt,
            Instant cancelledAt
    ) {
        public static DrawReportRowResponse of(ReportService.DrawReportRow r) {
            return new DrawReportRowResponse(
                    r.id(), r.title(), r.status(), r.ticketPrice(), r.prizePerWinner(),
                    r.combinationSize(), r.maxNumber(), r.totalTickets(), r.totalWinners(),
                    r.winningNumbers(), r.createdAt(), r.completedAt(), r.cancelledAt());
        }
    }
}
