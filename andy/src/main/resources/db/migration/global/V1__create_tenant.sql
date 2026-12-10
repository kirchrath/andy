CREATE TABLE tenant
(
    id                 UUID PRIMARY KEY,
    name               TEXT        NOT NULL,
    status             TEXT        NOT NULL,
    schema_name        TEXT        NOT NULL UNIQUE,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    version            BIGINT      NOT NULL
);
