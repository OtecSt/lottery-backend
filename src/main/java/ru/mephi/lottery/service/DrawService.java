package ru.mephi.lottery.service;

import org.jdbi.v3.core.Jdbi;
import ru.mephi.lottery.domain.*;
import ru.mephi.lottery.exception.ApiException;
import ru.mephi.lottery.repository.DrawRepository;
import ru.mephi.lottery.repository.DrawResultRepository;
import ru.mephi.lottery.repository.TicketRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

public class DrawService {

    private final Jdbi jdbi;
    private final DrawRepository draws;
    private final DrawResultRepository results;
    private final TicketRepository tickets;
    private final CombinationGenerator generator;

    public DrawService(Jdbi jdbi,
                       DrawRepository draws,
                       DrawResultRepository results,
                       TicketRepository tickets,
                       CombinationGenerator generator) {
        this.jdbi = jdbi;
        this.draws = draws;
        this.results = results;
        this.tickets = tickets;
        this.generator = generator;
    }

    public Draw create(long adminId,
                       String title,
                       String description,
                       BigDecimal ticketPrice,
                       BigDecimal prizePerWinner,
                       int combinationSize,
                       int maxNumber) {
        if (title == null || title.isBlank() || title.length() > 255) {
            throw new ApiException(400, "title must be 1..255");
        }
        if (combinationSize < 1 || combinationSize > 20) {
            throw new ApiException(400, "combinationSize must be 1..20");
        }
        if (maxNumber < 2 || maxNumber > 100) {
            throw new ApiException(400, "maxNumber must be 2..100");
        }
        if (combinationSize > maxNumber) {
            throw new ApiException(400, "combinationSize must be <= maxNumber");
        }
        if (ticketPrice == null || ticketPrice.signum() < 0) {
            throw new ApiException(400, "ticketPrice must be >= 0");
        }
        if (prizePerWinner == null || prizePerWinner.signum() < 0) {
            throw new ApiException(400, "prizePerWinner must be >= 0");
        }
        return jdbi.inTransaction(h -> {
            long id = draws.create(h, title, description, ticketPrice, prizePerWinner, combinationSize, maxNumber, adminId);
            return draws.findById(h, id).orElseThrow();
        });
    }

    public List<Draw> listActive() {
        return jdbi.withHandle(draws::findActive);
    }

    public List<Draw> listAll() {
        return jdbi.withHandle(draws::findAll);
    }

    public List<Draw> listByStatus(DrawStatus status) {
        return jdbi.withHandle(h -> draws.findByStatus(h, status));
    }

    public List<Draw> listHistory() {
        return jdbi.withHandle(draws::findCompleted);
    }

    public Draw get(long drawId) {
        return jdbi.withHandle(h -> draws.findById(h, drawId))
                .orElseThrow(() -> new ApiException(404, "draw not found"));
    }

    public Optional<DrawResult> getResult(long drawId) {
        return jdbi.withHandle(h -> results.findByDrawId(h, drawId));
    }

    public Draw activate(long drawId) {
        return jdbi.inTransaction(h -> {
            Draw draw = draws.findByIdForUpdate(h, drawId)
                    .orElseThrow(() -> new ApiException(404, "draw not found"));
            if (draw.status() != DrawStatus.CREATED) {
                throw new ApiException(409, "only CREATED draws can be activated, current=" + draw.status());
            }
            int updated = draws.updateStatus(h, drawId, DrawStatus.CREATED, DrawStatus.ACTIVE, "activated_at", Instant.now());
            if (updated != 1) throw new ApiException(409, "concurrent modification");
            return draws.findById(h, drawId).orElseThrow();
        });
    }

    /**
     * Закрытие тиража: ACTIVE → CLOSED → генерируем комбинацию → разрешаем все билеты → COMPLETED.
     * Всё одной транзакцией с FOR UPDATE для гарантии отсутствия гонок.
     */
    public CloseOutcome close(long drawId) {
        return jdbi.inTransaction(h -> {
            Draw draw = draws.findByIdForUpdate(h, drawId)
                    .orElseThrow(() -> new ApiException(404, "draw not found"));
            if (draw.status() != DrawStatus.ACTIVE) {
                throw new ApiException(409, "only ACTIVE draws can be closed, current=" + draw.status());
            }
            Instant now = Instant.now();

            int closed = draws.updateStatus(h, drawId, DrawStatus.ACTIVE, DrawStatus.CLOSED, "closed_at", now);
            if (closed != 1) throw new ApiException(409, "concurrent modification");

            List<Integer> winning = generator.generate(draw.combinationSize(), draw.maxNumber());
            HashSet<Integer> winningSet = new HashSet<>(winning);

            List<Ticket> all = tickets.findByDraw(h, drawId);
            int winners = 0;
            for (Ticket t : all) {
                boolean win = matches(t.numbers(), winningSet, draw.combinationSize());
                BigDecimal prize = win ? draw.prizePerWinner() : BigDecimal.ZERO;
                int updated = tickets.resolve(h, t.id(),
                        win ? TicketStatus.WIN : TicketStatus.LOSE,
                        prize, now);
                if (updated != 1) {
                    // билет не PENDING_RESULT — пропускаем (не должно происходить, но не валим транзакцию)
                    continue;
                }
                if (win) winners++;
            }

            results.save(h, drawId, winning, all.size(), winners);

            int completed = draws.updateStatus(h, drawId, DrawStatus.CLOSED, DrawStatus.COMPLETED, "completed_at", now);
            if (completed != 1) throw new ApiException(409, "failed to mark COMPLETED");

            Draw refreshed = draws.findById(h, drawId).orElseThrow();
            DrawResult result = results.findByDrawId(h, drawId).orElseThrow();
            return new CloseOutcome(refreshed, result, all.size(), winners);
        });
    }

    /** Отмена тиража админом — возможна на любом нетерминальном статусе. */
    public Draw cancel(long drawId) {
        return jdbi.inTransaction(h -> {
            Draw draw = draws.findByIdForUpdate(h, drawId)
                    .orElseThrow(() -> new ApiException(404, "draw not found"));
            if (draw.status().isTerminal()) {
                throw new ApiException(409, "cannot cancel terminal draw, current=" + draw.status());
            }
            Instant now = Instant.now();
            int updated = draws.updateStatus(h, drawId, draw.status(), DrawStatus.CANCELLED, "cancelled_at", now);
            if (updated != 1) throw new ApiException(409, "concurrent modification");
            tickets.cancelAllForDraw(h, drawId, now);
            return draws.findById(h, drawId).orElseThrow();
        });
    }

    private boolean matches(List<Integer> ticketNumbers, HashSet<Integer> winning, int size) {
        if (ticketNumbers.size() != size) return false;
        HashSet<Integer> tset = new HashSet<>(ticketNumbers);
        return tset.equals(winning);
    }

    public record CloseOutcome(Draw draw, DrawResult result, int totalTickets, int totalWinners) {}
}
