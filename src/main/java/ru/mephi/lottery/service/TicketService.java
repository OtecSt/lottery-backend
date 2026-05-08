package ru.mephi.lottery.service;

import org.jdbi.v3.core.Jdbi;
import ru.mephi.lottery.domain.Draw;
import ru.mephi.lottery.domain.DrawStatus;
import ru.mephi.lottery.domain.Ticket;
import ru.mephi.lottery.exception.ApiException;
import ru.mephi.lottery.repository.DrawRepository;
import ru.mephi.lottery.repository.TicketRepository;

import java.util.HashSet;
import java.util.List;

public class TicketService {

    private final Jdbi jdbi;
    private final DrawRepository draws;
    private final TicketRepository tickets;

    public TicketService(Jdbi jdbi, DrawRepository draws, TicketRepository tickets) {
        this.jdbi = jdbi;
        this.draws = draws;
        this.tickets = tickets;
    }

    public Ticket buy(long userId, long drawId, List<Integer> numbers) {
        if (numbers == null || numbers.isEmpty()) {
            throw new ApiException(400, "numbers must not be empty");
        }
        return jdbi.inTransaction(h -> {
            Draw draw = draws.findByIdForUpdate(h, drawId)
                    .orElseThrow(() -> new ApiException(404, "draw not found"));
            if (draw.status() != DrawStatus.ACTIVE) {
                throw new ApiException(409, "draw is not active, status=" + draw.status());
            }
            validateNumbers(numbers, draw.combinationSize(), draw.maxNumber());
            long id = tickets.create(h, drawId, userId, numbers);
            return tickets.findById(h, id).orElseThrow();
        });
    }

    public List<Ticket> listMine(long userId) {
        return jdbi.withHandle(h -> tickets.findByUser(h, userId));
    }

    public Ticket getOwned(long userId, long ticketId) {
        Ticket t = jdbi.withHandle(h -> tickets.findById(h, ticketId))
                .orElseThrow(() -> new ApiException(404, "ticket not found"));
        if (t.userId() != userId) {
            // не раскрываем существование чужого билета
            throw new ApiException(404, "ticket not found");
        }
        return t;
    }

    public Ticket getAdmin(long ticketId) {
        return jdbi.withHandle(h -> tickets.findById(h, ticketId))
                .orElseThrow(() -> new ApiException(404, "ticket not found"));
    }

    public List<Ticket> listByDraw(long drawId) {
        return jdbi.withHandle(h -> tickets.findByDraw(h, drawId));
    }

    private void validateNumbers(List<Integer> numbers, int combinationSize, int maxNumber) {
        if (numbers.size() != combinationSize) {
            throw new ApiException(400, "expected " + combinationSize + " numbers, got " + numbers.size());
        }
        HashSet<Integer> seen = new HashSet<>();
        for (Integer n : numbers) {
            if (n == null) throw new ApiException(400, "numbers must not contain null");
            if (n < 1 || n > maxNumber) {
                throw new ApiException(400, "number " + n + " is out of range [1.." + maxNumber + "]");
            }
            if (!seen.add(n)) {
                throw new ApiException(400, "numbers must be unique, duplicate=" + n);
            }
        }
    }
}
