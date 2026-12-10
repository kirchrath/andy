CREATE TABLE project
(
    id                 UUID PRIMARY KEY,
    name               TEXT        NOT NULL,
    name_key           TEXT        NOT NULL,
    description        TEXT,
    status             TEXT        NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);

CREATE UNIQUE INDEX project_name_key ON project (name_key) WHERE status <> 'REJECTED';
