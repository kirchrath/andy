-- Files of the tenant (documents of contracts and invoices). The content is in its own table, so lists do not load it.
CREATE TABLE document
(
    id                 UUID PRIMARY KEY,
    owner_type         TEXT        NOT NULL,
    owner_id           UUID        NOT NULL,
    file_name          TEXT        NOT NULL,
    content_type       TEXT        NOT NULL,
    size               BIGINT      NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);

CREATE INDEX document_owner ON document (owner_type, owner_id);

CREATE TABLE document_content
(
    id      UUID PRIMARY KEY REFERENCES document (id) ON DELETE CASCADE,
    content BYTEA  NOT NULL,
    version BIGINT NOT NULL
);
