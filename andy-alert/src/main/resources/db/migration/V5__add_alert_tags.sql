-- Tags of the alert: one row per tag, so that the lists can be filtered by tag.
CREATE TABLE alert_tag
(
    id        UUID PRIMARY KEY,
    alert_id UUID NOT NULL REFERENCES alert (id) ON DELETE CASCADE,
    tag       TEXT NOT NULL,
    UNIQUE (alert_id, tag)
);

CREATE INDEX alert_tag_tag_idx ON alert_tag (tag);
