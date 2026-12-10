CREATE TABLE input
(
    id                 UUID PRIMARY KEY,
    text               TEXT        NOT NULL,
    status             TEXT        NOT NULL,
    attempts           INTEGER     NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);

CREATE INDEX input_status ON input (status);
CREATE INDEX input_created_date ON input (created_date);

-- From one input several tasks can result: its id is no unique key of a task.
DROP INDEX task_source;
CREATE INDEX task_source ON task (source, source_id);
