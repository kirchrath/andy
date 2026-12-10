CREATE TABLE task
(
    id                 UUID PRIMARY KEY,
    source             TEXT        NOT NULL,
    source_id          UUID,
    origin_from        TEXT,
    origin_subject     TEXT,
    title              TEXT        NOT NULL,
    description        TEXT,
    due_date           TIMESTAMPTZ,
    priority           TEXT        NOT NULL,
    status             TEXT        NOT NULL,
    completed_date     TIMESTAMPTZ,
    edited             BOOLEAN     NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);

CREATE UNIQUE INDEX task_source ON task (source, source_id);
CREATE INDEX task_due_date ON task (due_date);
CREATE INDEX task_status ON task (status);
