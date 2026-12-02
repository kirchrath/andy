-- Items of the shopping list; the data comes from andy-core (source CORE) or from the user (source MANUAL).
CREATE TABLE core_shopping_item_projection
(
    id                    UUID PRIMARY KEY,
    core_shopping_item_id UUID   NOT NULL UNIQUE,
    version               BIGINT NOT NULL
);

CREATE TABLE shopping_item
(
    id                 UUID PRIMARY KEY,
    source             TEXT        NOT NULL,
    source_id          UUID,
    area               TEXT        NOT NULL,
    project_id         UUID,
    name               TEXT        NOT NULL,
    quantity           NUMERIC(14, 3),
    unit               TEXT,
    category           TEXT,
    note               TEXT,
    status             TEXT        NOT NULL,
    bought_date        TIMESTAMPTZ,
    edited             BOOLEAN     NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    version            BIGINT      NOT NULL,
    UNIQUE (source, source_id)
);

CREATE INDEX shopping_item_area_status_idx ON shopping_item (area, status);
CREATE INDEX shopping_item_project_id_idx ON shopping_item (project_id);

-- A copy of the projects of andy-project lets the service check a chosen project.
CREATE TABLE project_projection
(
    id         UUID PRIMARY KEY,
    project_id UUID   NOT NULL UNIQUE,
    version    BIGINT NOT NULL,
    area       TEXT   NOT NULL,
    status     TEXT   NOT NULL
);
