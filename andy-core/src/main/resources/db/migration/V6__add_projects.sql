CREATE TABLE project_projection
(
    id          UUID PRIMARY KEY,
    project_id  UUID   NOT NULL UNIQUE,
    version     BIGINT NOT NULL,
    area        TEXT   NOT NULL,
    name        TEXT   NOT NULL,
    name_key    TEXT   NOT NULL,
    description TEXT,
    status      TEXT   NOT NULL
);

CREATE INDEX project_projection_area_status_idx ON project_projection (area, status);

ALTER TABLE inbound_event ADD COLUMN project_id UUID;
ALTER TABLE outbound_event ADD COLUMN project_id UUID;
