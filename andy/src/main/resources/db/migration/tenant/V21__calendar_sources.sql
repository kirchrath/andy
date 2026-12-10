-- Calendar sources have an address instead of host, port and mailbox.
ALTER TABLE source ADD COLUMN url TEXT;
ALTER TABLE source ALTER COLUMN host DROP NOT NULL;
ALTER TABLE source ALTER COLUMN port DROP NOT NULL;
ALTER TABLE source ALTER COLUMN mailbox DROP NOT NULL;

ALTER TABLE source_cursor ADD COLUMN sync_token TEXT;

-- The elements a source made from its entries (an entry of a calendar can make several, e.g. the instances of a series), and
-- how often each changed in the source.
CREATE TABLE source_element
(
    id                 UUID PRIMARY KEY,
    source_id          UUID        NOT NULL REFERENCES source (id) ON DELETE CASCADE,
    href               TEXT        NOT NULL,
    kind               TEXT        NOT NULL,
    revision           BIGINT      NOT NULL,
    deleted            BOOLEAN     NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);

CREATE INDEX source_element_href ON source_element (source_id, href);

-- The revision of the source that the element applied last.
ALTER TABLE task ADD COLUMN source_revision BIGINT;
ALTER TABLE appointment ADD COLUMN source_revision BIGINT;
