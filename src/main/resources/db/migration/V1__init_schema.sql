-- Users
CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(64)  NOT NULL UNIQUE,
    password_hash VARCHAR(120) NOT NULL,
    role          VARCHAR(16)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_users_role CHECK (role IN ('USER','ADMIN'))
);

-- Draws
CREATE TABLE draws (
    id                BIGSERIAL PRIMARY KEY,
    title             VARCHAR(255)   NOT NULL,
    description       TEXT,
    ticket_price      NUMERIC(12,2)  NOT NULL DEFAULT 0,
    prize_per_winner  NUMERIC(12,2)  NOT NULL DEFAULT 0,
    combination_size  INTEGER        NOT NULL,
    max_number        INTEGER        NOT NULL,
    status            VARCHAR(16)    NOT NULL DEFAULT 'CREATED',
    created_by        BIGINT         NOT NULL REFERENCES users(id),
    created_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),
    activated_at      TIMESTAMPTZ,
    closed_at         TIMESTAMPTZ,
    completed_at      TIMESTAMPTZ,
    cancelled_at      TIMESTAMPTZ,
    CONSTRAINT chk_draws_status CHECK (status IN ('CREATED','ACTIVE','CLOSED','COMPLETED','CANCELLED')),
    CONSTRAINT chk_draws_combination_size CHECK (combination_size BETWEEN 1 AND 20),
    CONSTRAINT chk_draws_max_number CHECK (max_number BETWEEN 2 AND 100),
    CONSTRAINT chk_draws_combination_fits CHECK (combination_size <= max_number),
    CONSTRAINT chk_draws_price_nonneg CHECK (ticket_price >= 0),
    CONSTRAINT chk_draws_prize_nonneg CHECK (prize_per_winner >= 0)
);

-- Draw results (1:1 with draws — present only after the draw is computed)
CREATE TABLE draw_results (
    id               BIGSERIAL PRIMARY KEY,
    draw_id          BIGINT       NOT NULL UNIQUE REFERENCES draws(id) ON DELETE CASCADE,
    winning_numbers  INTEGER[]    NOT NULL,
    generated_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    total_tickets    INTEGER      NOT NULL DEFAULT 0,
    total_winners    INTEGER      NOT NULL DEFAULT 0
);

-- Tickets
CREATE TABLE tickets (
    id            BIGSERIAL PRIMARY KEY,
    draw_id       BIGINT        NOT NULL REFERENCES draws(id) ON DELETE CASCADE,
    user_id       BIGINT        NOT NULL REFERENCES users(id),
    numbers       INTEGER[]     NOT NULL,
    status        VARCHAR(16)   NOT NULL DEFAULT 'PENDING_RESULT',
    prize         NUMERIC(12,2) NOT NULL DEFAULT 0,
    purchased_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    resolved_at   TIMESTAMPTZ,
    CONSTRAINT chk_tickets_status CHECK (status IN ('PENDING_RESULT','WIN','LOSE','CANCELLED')),
    CONSTRAINT chk_tickets_prize_nonneg CHECK (prize >= 0)
);
