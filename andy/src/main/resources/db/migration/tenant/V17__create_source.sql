CREATE TABLE source
(
    id                 UUID PRIMARY KEY,
    owner              TEXT        NOT NULL,
    type               TEXT        NOT NULL,
    name               TEXT        NOT NULL,
    host               TEXT        NOT NULL,
    port               INTEGER     NOT NULL,
    username           TEXT        NOT NULL,
    password           TEXT        NOT NULL,
    mailbox            TEXT        NOT NULL,
    since              DATE        NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);

CREATE INDEX source_owner ON source (owner);
