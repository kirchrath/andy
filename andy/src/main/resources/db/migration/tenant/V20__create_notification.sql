CREATE TABLE notification
(
    id                 UUID PRIMARY KEY,
    recipient          TEXT        NOT NULL,
    kind               TEXT        NOT NULL,
    subject_id         UUID        NOT NULL,
    text               TEXT        NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);

CREATE INDEX notification_recipient ON notification (recipient);
CREATE INDEX notification_subject ON notification (kind, subject_id);

-- A source that cannot be read gets a counter; the position of the mailbox is only known after the first successful read.
ALTER TABLE source_cursor ALTER COLUMN uid_validity DROP NOT NULL;
ALTER TABLE source_cursor ALTER COLUMN last_uid DROP NOT NULL;
ALTER TABLE source_cursor ADD COLUMN failures INTEGER NOT NULL DEFAULT 0;
