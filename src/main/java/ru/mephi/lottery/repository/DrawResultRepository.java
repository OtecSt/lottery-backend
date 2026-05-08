package ru.mephi.lottery.repository;

import org.jdbi.v3.core.Handle;
import ru.mephi.lottery.domain.DrawResult;

import java.util.List;
import java.util.Optional;

public class DrawResultRepository {

    public long save(Handle h, long drawId, List<Integer> winningNumbers, int totalTickets, int totalWinners) {
        Integer[] arr = winningNumbers.toArray(new Integer[0]);
        return h.createUpdate("""
                INSERT INTO draw_results(draw_id, winning_numbers, total_tickets, total_winners)
                VALUES (:draw_id, :nums, :tt, :tw)
                """)
                .bind("draw_id", drawId)
                .bindArray("nums", Integer.class, arr)
                .bind("tt", totalTickets)
                .bind("tw", totalWinners)
                .executeAndReturnGeneratedKeys("id")
                .mapTo(Long.class)
                .one();
    }

    public Optional<DrawResult> findByDrawId(Handle h, long drawId) {
        return h.createQuery("SELECT * FROM draw_results WHERE draw_id = :id")
                .bind("id", drawId)
                .map(RowMappers.drawResult())
                .findOne();
    }
}
