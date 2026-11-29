-- The project of an element; a copy of the projects of luna-project lets the service check a chosen project.
ALTER TABLE note ADD COLUMN project_id UUID;
CREATE INDEX note_project_id_idx ON note (project_id);

CREATE TABLE project_projection (
    id         UUID PRIMARY KEY,
    project_id UUID    NOT NULL UNIQUE,
    version    BIGINT  NOT NULL,
    area       TEXT    NOT NULL,
    status     TEXT    NOT NULL
);
