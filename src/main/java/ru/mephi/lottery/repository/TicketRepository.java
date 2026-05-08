package ru.mephi.lottery.repository;

import org.jdbi.v3.core.Handle;
import ru.mephi.lottery.domain.Ticket;
import ru.mephi.lottery.domain.TicketStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public class TicketRepository {

    public long create(Handle h, long drawId, long userId, List<Integer> numbers) {
        Integer[] arr = numbers.toArray(new Integer[0]);
        return h.createUpdate("""
                INSERT INTO tickets(draw_id, user_id, numbers, status)
                VALUES (:draw, :user, :nums, 'PENDING_RESULT')
                """)
                .bind("draw", drawId)
                .bind("user", userId)
                .bindArray("nums", Integer.class, arr)
                .executeAndReturnGeneratedKeys("id")
                .mapTo(Long.class)
                .one();
    }

    public Optional<Ticket> findById(Handle h, long id) {
        return h.createQuery("SELECT * FROM tickets WHERE id = :id")
                .bind("id", id)
                .map(RowMappers.ticket())
                .findOne();
    }

    public List<Ticket> findByUser(Handle h, long userId) {
        return h.createQuery("""
                SELECT * FROM tickets
                WHERE user_id = :user
                ORDER BY purchased_at DESC, id DESC
                """)
                .bind("user", userId)
                .map(RowMappers.ticket())
                .list();
    }

    public List<Ticket> findByDraw(Handle h, long drawId) {
        return h.createQuery("""
                SELECT * FROM tickets
                WHERE draw_id = :draw
                ORDER BY id
                """)
                .bind("draw", drawId)
                .map(RowMappers.ticket())
                .list();
    }

    public int countByDraw(Handle h, long drawId) {
        return h.createQuery("SELECT COUNT(*) FROM tickets WHERE draw_id = :draw")
                .bind("draw", drawId)
                .mapTo(Integer.class)
                .one();
    }

    public int resolve(Handle h, long ticketId, TicketStatus newStatus, BigDecimal prize, Instant resolvedAt) {
        return h.createUpdate("""
                UPDATE tickets
                SET status = :status, prize = :prize, resolved_at = :ts
                WHERE id = :id AND status = 'PENDING_RESULT'
                """)
                .bind("status", newStatus.name())
                .bind("prize", prize)
                .bind("ts", resolvedAt)
                .bind("id", ticketId)
                .execute();
    }

    public int cancelAllForDraw(Handle h, long drawId, Instant resolvedAt) {
        return h.createUpdate("""
                UPDATE tickets
                SET status = 'CANCELLED', resolved_at = :ts
                WHERE draw_id = :draw AND status = 'PENDING_RESULT'
                """)
                .bind("ts", resolvedAt)
                .bind("draw", drawId)
                .execute();
    }
}
