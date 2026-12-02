-- The AI settings of the local edition move into a schema of their own, so that every service that asks a model
-- (andy-core, andy-ask) reads them; andy-core stays the only writer. Existing settings are kept.
CREATE SCHEMA IF NOT EXISTS andy_ai;

CREATE TABLE andy_ai.ai_setting
(
    id                 UUID PRIMARY KEY,
    area               TEXT        NOT NULL UNIQUE,
    type               TEXT        NOT NULL,
    base_url           TEXT,
    model              TEXT        NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    version            BIGINT      NOT NULL
);

INSERT INTO andy_ai.ai_setting
SELECT id, area, type, base_url, model, created_date, last_modified_date, version
FROM ai_setting;

DROP TABLE ai_setting;
