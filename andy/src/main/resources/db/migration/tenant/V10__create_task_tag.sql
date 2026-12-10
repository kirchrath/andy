CREATE TABLE task_tag
(
    id      UUID PRIMARY KEY,
    task_id UUID NOT NULL REFERENCES task (id),
    tag     TEXT NOT NULL,
    UNIQUE (task_id, tag)
);

CREATE INDEX task_tag_tag ON task_tag (tag);
