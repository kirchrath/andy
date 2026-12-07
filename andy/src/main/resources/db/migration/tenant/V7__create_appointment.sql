CREATE TABLE appointment
(
    id                 UUID PRIMARY KEY,
    source             TEXT        NOT NULL,
    source_id          UUID,
    origin_from        TEXT,
    origin_subject     TEXT,
    title              TEXT        NOT NULL,
    start              TIMESTAMPTZ NOT NULL,
    "end"              TIMESTAMPTZ,
    all_day            BOOLEAN     NOT NULL,
    location           TEXT,
    description        TEXT,
    effective_end      TIMESTAMPTZ NOT NULL,
    status             TEXT        NOT NULL,
    cancelled_date     TIMESTAMPTZ,
    edited             BOOLEAN     NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);

CREATE INDEX appointment_source ON appointment (source, source_id);
CREATE INDEX appointment_effective_end ON appointment (effective_end, start);
CREATE INDEX appointment_start ON appointment (start);
