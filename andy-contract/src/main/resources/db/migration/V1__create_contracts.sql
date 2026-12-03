-- Contracts of the user; the data comes from andy-core (source CORE) until the user edits it.
CREATE TABLE core_contract_projection
(
    id              UUID PRIMARY KEY,
    core_contract_id UUID   NOT NULL UNIQUE,
    version         BIGINT NOT NULL
);

CREATE TABLE contract
(
    id                 UUID PRIMARY KEY,
    source             TEXT           NOT NULL,
    source_id          UUID,
    area               TEXT           NOT NULL,
    project_id         UUID,
    origin_source      TEXT,
    origin_from        TEXT,
    origin_subject     TEXT,
    counterparty          TEXT        NOT NULL,
    title                 TEXT        NOT NULL,
    start_date            TIMESTAMPTZ,
    end_date              TIMESTAMPTZ,
    cancellation_deadline TIMESTAMPTZ,
    description           TEXT,
    status                TEXT        NOT NULL,
    cancelled_date        TIMESTAMPTZ,
    edited             BOOLEAN        NOT NULL,
    created_date       TIMESTAMPTZ    NOT NULL,
    last_modified_date TIMESTAMPTZ    NOT NULL,
    version            BIGINT         NOT NULL,
    UNIQUE (source, source_id)
);

CREATE INDEX contract_status_cancellation_deadline_idx ON contract (status, cancellation_deadline);
CREATE INDEX contract_project_id_idx ON contract (project_id);

-- A copy of the projects of andy-project lets the service check a chosen project.
CREATE TABLE project_projection
(
    id         UUID PRIMARY KEY,
    project_id UUID   NOT NULL UNIQUE,
    version    BIGINT NOT NULL,
    area       TEXT   NOT NULL,
    status     TEXT   NOT NULL
);

-- Tags of the contract: one row per tag, so that the lists can be filtered by tag.
CREATE TABLE contract_tag
(
    id         UUID PRIMARY KEY,
    contract_id UUID NOT NULL REFERENCES contract (id) ON DELETE CASCADE,
    tag        TEXT NOT NULL,
    UNIQUE (contract_id, tag)
);

CREATE INDEX contract_tag_tag_idx ON contract_tag (tag);
