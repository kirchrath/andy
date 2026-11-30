-- Tags of the appointment: one row per tag, so that the lists can be filtered by tag.
CREATE TABLE appointment_tag
(
    id        UUID PRIMARY KEY,
    appointment_id UUID NOT NULL REFERENCES appointment (id) ON DELETE CASCADE,
    tag       TEXT NOT NULL,
    UNIQUE (appointment_id, tag)
);

CREATE INDEX appointment_tag_tag_idx ON appointment_tag (tag);
