CREATE INDEX idx_draws_status        ON draws(status);
CREATE INDEX idx_draws_created_at    ON draws(created_at DESC);
CREATE INDEX idx_tickets_user_id     ON tickets(user_id);
CREATE INDEX idx_tickets_draw_id     ON tickets(draw_id);
CREATE INDEX idx_tickets_status      ON tickets(status);
CREATE INDEX idx_tickets_user_draw   ON tickets(user_id, draw_id);
