-- Tags of the task: one row per tag, so that the lists can be filtered by tag.
CREATE TABLE task_tag
(
    id        UUID PRIMARY KEY,
    task_id UUID NOT NULL REFERENCES task (id) ON DELETE CASCADE,
    tag       TEXT NOT NULL,
    UNIQUE (task_id, tag)
);

CREATE INDEX task_tag_tag_idx ON task_tag (tag);
