-- What the questions to Andy read: one row per element or project (id of the element), kept up to date from the events of the
-- modules. The text is what a search looks at; start and until are the point in time the element belongs to (due date,
-- beginning of an appointment, creation of a note, next cancellation of a contract, due date of an invoice).
CREATE TABLE ask_item
(
    id           UUID PRIMARY KEY,
    kind         TEXT        NOT NULL,
    title        TEXT        NOT NULL,
    body         TEXT        NOT NULL DEFAULT '',
    status       TEXT,
    active       BOOLEAN     NOT NULL,
    starts_at    TIMESTAMPTZ,
    ends_at      TIMESTAMPTZ,
    project_id   UUID,
    tags         TEXT[]      NOT NULL DEFAULT '{}',
    version      BIGINT      NOT NULL,
    changed_date TIMESTAMPTZ NOT NULL
);

CREATE INDEX ask_item_kind ON ask_item (kind);
CREATE INDEX ask_item_starts ON ask_item (starts_at);
CREATE INDEX ask_item_project ON ask_item (project_id);
