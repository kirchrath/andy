-- The targets of a member: where elements of a kind are copied to (one target per member and kind).
CREATE TABLE target
(
    id                 UUID PRIMARY KEY,
    owner              TEXT        NOT NULL,
    kind               TEXT        NOT NULL,
    name               TEXT        NOT NULL,
    url                TEXT        NOT NULL,
    username           TEXT        NOT NULL,
    password           TEXT        NOT NULL,
    paused             BOOLEAN     NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL,
    UNIQUE (owner, kind)
);
