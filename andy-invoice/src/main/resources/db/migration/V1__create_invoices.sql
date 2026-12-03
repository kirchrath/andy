-- Invoices of the user; the data comes from andy-core (source CORE) until the user edits it.
CREATE TABLE core_invoice_projection
(
    id              UUID PRIMARY KEY,
    core_invoice_id UUID   NOT NULL UNIQUE,
    version         BIGINT NOT NULL
);

CREATE TABLE invoice
(
    id                 UUID PRIMARY KEY,
    source             TEXT           NOT NULL,
    source_id          UUID,
    area               TEXT           NOT NULL,
    project_id         UUID,
    origin_source      TEXT,
    origin_from        TEXT,
    origin_subject     TEXT,
    issuer             TEXT           NOT NULL,
    invoice_number     TEXT,
    amount             NUMERIC(14, 2) NOT NULL,
    currency           TEXT           NOT NULL,
    description        TEXT,
    due_date           TIMESTAMPTZ,
    status             TEXT           NOT NULL,
    paid_date          TIMESTAMPTZ,
    edited             BOOLEAN        NOT NULL,
    created_date       TIMESTAMPTZ    NOT NULL,
    last_modified_date TIMESTAMPTZ    NOT NULL,
    version            BIGINT         NOT NULL,
    UNIQUE (source, source_id)
);

CREATE INDEX invoice_status_due_date_idx ON invoice (status, due_date);
CREATE INDEX invoice_project_id_idx ON invoice (project_id);

-- A copy of the projects of andy-project lets the service check a chosen project.
CREATE TABLE project_projection
(
    id         UUID PRIMARY KEY,
    project_id UUID   NOT NULL UNIQUE,
    version    BIGINT NOT NULL,
    area       TEXT   NOT NULL,
    status     TEXT   NOT NULL
);

-- Tags of the invoice: one row per tag, so that the lists can be filtered by tag.
CREATE TABLE invoice_tag
(
    id         UUID PRIMARY KEY,
    invoice_id UUID NOT NULL REFERENCES invoice (id) ON DELETE CASCADE,
    tag        TEXT NOT NULL,
    UNIQUE (invoice_id, tag)
);

CREATE INDEX invoice_tag_tag_idx ON invoice_tag (tag);
