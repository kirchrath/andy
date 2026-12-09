CREATE TABLE web_push_key
(
    id          UUID PRIMARY KEY,
    public_key  TEXT   NOT NULL,
    private_key TEXT   NOT NULL,
    version     BIGINT NOT NULL
);

CREATE TABLE web_push_subscription
(
    id           UUID PRIMARY KEY,
    owner        TEXT        NOT NULL,
    endpoint     TEXT        NOT NULL UNIQUE,
    p256dh       TEXT        NOT NULL,
    auth         TEXT        NOT NULL,
    created_date TIMESTAMPTZ NOT NULL,
    version      BIGINT      NOT NULL
);

CREATE INDEX web_push_subscription_owner ON web_push_subscription (owner);
