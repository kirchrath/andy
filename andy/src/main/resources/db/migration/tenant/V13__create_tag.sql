CREATE TABLE tag
(
    id                 UUID PRIMARY KEY,
    name               TEXT        NOT NULL UNIQUE,
    last_used_at       TIMESTAMPTZ NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);

CREATE INDEX tag_last_used_at ON tag (last_used_at DESC);
