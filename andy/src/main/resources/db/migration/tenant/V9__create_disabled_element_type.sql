CREATE TABLE disabled_element_type
(
    id                 UUID PRIMARY KEY,
    type               TEXT        NOT NULL UNIQUE,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);
