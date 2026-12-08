-- The contracts of the tenant; cancellation_date is a date a member set, the computed next cancellation date is not stored.
CREATE TABLE contract
(
    id                 UUID PRIMARY KEY,
    provider           TEXT,
    title              TEXT        NOT NULL,
    contract_number    TEXT,
    start_date         DATE,
    duration_months    INTEGER,
    notice_amount      INTEGER,
    notice_unit        TEXT,
    cost_amount        NUMERIC(14, 2),
    cost_currency      TEXT,
    cost_interval      TEXT,
    cancellation_date  DATE,
    lead_weeks         INTEGER     NOT NULL,
    status             TEXT        NOT NULL,
    end_date           DATE,
    triggered_by       TEXT,
    edited             BOOLEAN     NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);
