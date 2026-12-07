CREATE TABLE note_tag
(
    id      UUID PRIMARY KEY,
    note_id UUID NOT NULL REFERENCES note (id),
    tag     TEXT NOT NULL,
    UNIQUE (note_id, tag)
);

CREATE INDEX note_tag_tag ON note_tag (tag);
