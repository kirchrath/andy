CREATE TABLE project
(
    id                 UUID PRIMARY KEY,
    name               TEXT        NOT NULL,
    name_key           TEXT        NOT NULL,
    description        TEXT,
    status             TEXT        NOT NULL,
    area               TEXT        NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    version            BIGINT      NOT NULL
);

-- A name is unique per area, unless the project was rejected.
CREATE UNIQUE INDEX project_area_name_key_idx ON project (area, name_key) WHERE status <> 'REJECTED';
CREATE INDEX project_status_area_created_date_idx ON project (status, area, created_date);
