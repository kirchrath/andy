CREATE TABLE oauth_application
(
    id                 UUID PRIMARY KEY,
    provider           TEXT        NOT NULL UNIQUE,
    client_id          TEXT        NOT NULL,
    client_secret      TEXT,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);
