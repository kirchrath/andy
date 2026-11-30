-- Tags of the elements; the AI proposes them, the element services store and extend them.
ALTER TABLE task_element ADD COLUMN tags TEXT[] NOT NULL DEFAULT '{}';
ALTER TABLE task_element ALTER COLUMN tags DROP DEFAULT;
ALTER TABLE note_element ADD COLUMN tags TEXT[] NOT NULL DEFAULT '{}';
ALTER TABLE note_element ALTER COLUMN tags DROP DEFAULT;
ALTER TABLE appointment_element ADD COLUMN tags TEXT[] NOT NULL DEFAULT '{}';
ALTER TABLE appointment_element ALTER COLUMN tags DROP DEFAULT;
ALTER TABLE alert_element ADD COLUMN tags TEXT[] NOT NULL DEFAULT '{}';
ALTER TABLE alert_element ALTER COLUMN tags DROP DEFAULT;

-- The tags the AI assigned so far, per life area: they are offered to the AI again so that it reuses them.
CREATE TABLE core_tag
(
    id                 UUID PRIMARY KEY,
    area               TEXT        NOT NULL,
    name               TEXT        NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    version            BIGINT      NOT NULL,
    UNIQUE (area, name)
);
