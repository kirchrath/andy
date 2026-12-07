CREATE TABLE note
(
    id                 UUID PRIMARY KEY,
    source             TEXT        NOT NULL,
    source_id          UUID,
    origin_from        TEXT,
    origin_subject     TEXT,
    title              TEXT        NOT NULL,
    summary            TEXT        NOT NULL,
    status             TEXT        NOT NULL,
    archived_date      TIMESTAMPTZ,
    edited             BOOLEAN     NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);

CREATE INDEX note_source ON note (source, source_id);
CREATE INDEX note_status ON note (status, created_date);
