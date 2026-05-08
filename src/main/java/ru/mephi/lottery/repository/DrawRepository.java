package ru.mephi.lottery.repository;

import org.jdbi.v3.core.Handle;
import ru.mephi.lottery.domain.Draw;
import ru.mephi.lottery.domain.DrawStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public class DrawRepository {

    public long create(Handle h,
                       String title,
                       String description,
                       BigDecimal ticketPrice,
                       BigDecimal prizePerWinner,
                       int combinationSize,
                       int maxNumber,
                       long createdBy) {
        return h.createUpdate("""
                INSERT INTO draws(title, description, ticket_price, prize_per_winner,
                                  combination_size, max_number, status, created_by)
                VALUES (:title, :description, :price, :prize, :size, :max, 'CREATED', :user)
                """)
                .bind("title", title)
                .bind("description", description)
                .bind("price", ticketPrice)
                .bind("prize", prizePerWinner)
                .bind("size", combinationSize)
                .bind("max", maxNumber)
                .bind("user", createdBy)
                .executeAndReturnGeneratedKeys("id")
                .mapTo(Long.class)
                .one();
    }

    public Optional<Draw> findById(Handle h, long id) {
        return h.createQuery("SELECT * FROM draws WHERE id = :id")
                .bind("id", id)
                .map(RowMappers.draw())
                .findOne();
    }

    public Optional<Draw> findByIdForUpdate(Handle h, long id) {
        return h.createQuery("SELECT * FROM draws WHERE id = :id FOR UPDATE")
                .bind("id", id)
                .map(RowMappers.draw())
                .findOne();
    }

    public List<Draw> findActive(Handle h) {
        return h.createQuery("""
                SELECT * FROM draws
                WHERE status = 'ACTIVE'
                ORDER BY activated_at DESC NULLS LAST, id DESC
                """)
                .map(RowMappers.draw())
                .list();
    }

    public List<Draw> findByStatus(Handle h, DrawStatus status) {
        return h.createQuery("""
                SELECT * FROM draws
                WHERE status = :status
                ORDER BY created_at DESC
                """)
                .bind("status", status.name())
                .map(RowMappers.draw())
                .list();
    }

    public List<Draw> findCompleted(Handle h) {
        return h.createQuery("""
                SELECT * FROM draws
                WHERE status IN ('COMPLETED','CANCELLED')
                ORDER BY COALESCE(completed_at, cancelled_at) DESC NULLS LAST, id DESC
                """)
                .map(RowMappers.draw())
                .list();
    }

    public List<Draw> findAll(Handle h) {
        return h.createQuery("SELECT * FROM draws ORDER BY id DESC")
                .map(RowMappers.draw())
                .list();
    }

    public int updateStatus(Handle h, long drawId, DrawStatus from, DrawStatus to, String tsColumn, Instant ts) {
        // tsColumn must be a known constant — never user-supplied
        if (tsColumn != null && !List.of("activated_at", "closed_at", "completed_at", "cancelled_at").contains(tsColumn)) {
            throw new IllegalArgumentException("Illegal timestamp column: " + tsColumn);
        }
        String sql = tsColumn == null
                ? "UPDATE draws SET status = :to WHERE id = :id AND status = :from"
                : "UPDATE draws SET status = :to, " + tsColumn + " = :ts WHERE id = :id AND status = :from";

        var u = h.createUpdate(sql)
                .bind("to", to.name())
                .bind("from", from.name())
                .bind("id", drawId);
        if (tsColumn != null) u.bind("ts", ts);
        return u.execute();
    }
}
