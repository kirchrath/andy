CREATE TABLE ai_setting
(
    id                 UUID PRIMARY KEY,
    type               TEXT        NOT NULL,
    base_url           TEXT,
    model              TEXT        NOT NULL,
    api_key            TEXT,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);

-- At most one setting per tenant.
CREATE UNIQUE INDEX ai_setting_single ON ai_setting ((true));
