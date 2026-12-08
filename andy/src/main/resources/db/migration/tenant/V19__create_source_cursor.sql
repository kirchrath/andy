-- How far a source was read; kept apart from the source, so reading does not change the version the member edits.
CREATE TABLE source_cursor
(
    id                 UUID PRIMARY KEY,
    source_id          UUID        NOT NULL UNIQUE REFERENCES source (id) ON DELETE CASCADE,
    uid_validity       BIGINT      NOT NULL,
    last_uid           BIGINT      NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);
