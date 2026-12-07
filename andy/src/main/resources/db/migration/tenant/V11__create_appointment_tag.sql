CREATE TABLE appointment_tag
(
    id      UUID PRIMARY KEY,
    appointment_id UUID NOT NULL REFERENCES appointment (id),
    tag     TEXT NOT NULL,
    UNIQUE (appointment_id, tag)
);

CREATE INDEX appointment_tag_tag ON appointment_tag (tag);
