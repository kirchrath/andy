-- Tags of the note: one row per tag, so that the lists can be filtered by tag.
CREATE TABLE note_tag
(
    id        UUID PRIMARY KEY,
    note_id UUID NOT NULL REFERENCES note (id) ON DELETE CASCADE,
    tag       TEXT NOT NULL,
    UNIQUE (note_id, tag)
);

CREATE INDEX note_tag_tag_idx ON note_tag (tag);
