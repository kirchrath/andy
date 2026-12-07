ALTER TABLE input
    ADD COLUMN queued_at       TIMESTAMPTZ,
    ADD COLUMN next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN failure         TEXT;

CREATE INDEX input_next_attempt ON input (status, next_attempt_at);
