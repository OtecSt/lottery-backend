package ru.mephi.lottery.repository;

import org.jdbi.v3.core.mapper.RowMapper;
import ru.mephi.lottery.domain.*;

import java.math.BigDecimal;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * RowMapper-фабрики для доменных объектов. Без внешних зависимостей.
 */
public final class RowMappers {

    private RowMappers() {}

    public static RowMapper<User> user() {
        return (rs, ctx) -> new User(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("password_hash"),
                Role.valueOf(rs.getString("role")),
                rs.getTimestamp("created_at").toInstant()
        );
    }

    public static RowMapper<Draw> draw() {
        return (rs, ctx) -> new Draw(
                rs.getLong("id"),
                rs.getString("title"),
                rs.getString("description"),
                rs.getBigDecimal("ticket_price"),
                rs.getBigDecimal("prize_per_winner"),
                rs.getInt("combination_size"),
                rs.getInt("max_number"),
                DrawStatus.valueOf(rs.getString("status")),
                rs.getLong("created_by"),
                rs.getTimestamp("created_at").toInstant(),
                instantOrNull(rs, "activated_at"),
                instantOrNull(rs, "closed_at"),
                instantOrNull(rs, "completed_at"),
                instantOrNull(rs, "cancelled_at")
        );
    }

    public static RowMapper<DrawResult> drawResult() {
        return (rs, ctx) -> new DrawResult(
                rs.getLong("id"),
                rs.getLong("draw_id"),
                intArray(rs, "winning_numbers"),
                rs.getTimestamp("generated_at").toInstant(),
                rs.getInt("total_tickets"),
                rs.getInt("total_winners")
        );
    }

    public static RowMapper<Ticket> ticket() {
        return (rs, ctx) -> new Ticket(
                rs.getLong("id"),
                rs.getLong("draw_id"),
                rs.getLong("user_id"),
                intArray(rs, "numbers"),
                TicketStatus.valueOf(rs.getString("status")),
                rs.getBigDecimal("prize") == null ? BigDecimal.ZERO : rs.getBigDecimal("prize"),
                rs.getTimestamp("purchased_at").toInstant(),
                instantOrNull(rs, "resolved_at")
        );
    }

    private static Instant instantOrNull(ResultSet rs, String column) throws SQLException {
        var ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toInstant();
    }

    private static List<Integer> intArray(ResultSet rs, String column) throws SQLException {
        Array arr = rs.getArray(column);
        if (arr == null) return List.of();
        Object raw = arr.getArray();
        if (raw instanceof Integer[] ints) return Arrays.asList(ints);
        if (raw instanceof Number[] nums) {
            Integer[] out = new Integer[nums.length];
            for (int i = 0; i < nums.length; i++) out[i] = nums[i].intValue();
            return Arrays.asList(out);
        }
        throw new SQLException("Unexpected array element type for column " + column);
    }
}
