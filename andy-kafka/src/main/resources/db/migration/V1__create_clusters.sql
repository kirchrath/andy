CREATE TABLE cluster
(
    id                 UUID PRIMARY KEY,
    name               TEXT        NOT NULL UNIQUE,
    enabled            BOOLEAN     NOT NULL,
    status             TEXT        NOT NULL,
    failures           INTEGER     NOT NULL,
    last_error         TEXT,
    last_polled_date   TIMESTAMPTZ,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    version            BIGINT      NOT NULL
);
