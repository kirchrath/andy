-- The project of an element; a copy of the projects of andy-project lets the service check a chosen project.
ALTER TABLE alert ADD COLUMN project_id UUID;
CREATE INDEX alert_project_id_idx ON alert (project_id);

CREATE TABLE project_projection (
    id         UUID PRIMARY KEY,
    project_id UUID    NOT NULL UNIQUE,
    version    BIGINT  NOT NULL,
    area       TEXT    NOT NULL,
    status     TEXT    NOT NULL
);
