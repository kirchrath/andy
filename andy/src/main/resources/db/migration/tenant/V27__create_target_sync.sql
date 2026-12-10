-- The state of an element in a target: what is to be sent, whether it arrived, and why not.
CREATE TABLE target_sync
(
    id                 UUID PRIMARY KEY,
    target_id          UUID        NOT NULL REFERENCES target (id) ON DELETE CASCADE,
    element_id         UUID        NOT NULL,
    element_version    BIGINT      NOT NULL,
    status             TEXT        NOT NULL,
    content            TEXT        NOT NULL,
    transferred        BOOLEAN     NOT NULL,
    transferred_date   TIMESTAMPTZ,
    attempts           INTEGER     NOT NULL,
    next_attempt       TIMESTAMPTZ NOT NULL,
    failure            TEXT,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL,
    UNIQUE (target_id, element_id)
);

CREATE INDEX target_sync_due ON target_sync (target_id, status, next_attempt);
