CREATE TABLE ask_conversation
(
    id                 UUID PRIMARY KEY,
    owner              TEXT        NOT NULL,
    title              TEXT        NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);

CREATE INDEX ask_conversation_owner ON ask_conversation (owner, last_modified_date);

CREATE TABLE ask_message
(
    id              UUID PRIMARY KEY,
    conversation_id UUID        NOT NULL REFERENCES ask_conversation (id) ON DELETE CASCADE,
    role            TEXT        NOT NULL,
    content         TEXT        NOT NULL,
    sources         TEXT[]      NOT NULL,
    created_date    TIMESTAMPTZ NOT NULL,
    version         BIGINT      NOT NULL
);

CREATE INDEX ask_message_conversation ON ask_message (conversation_id, created_date);
