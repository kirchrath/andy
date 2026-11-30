-- The AI provider of each life area in the local edition, chosen by the user in the application (the API key is not stored here).
CREATE TABLE ai_setting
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
