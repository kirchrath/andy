-- The shopping list of the tenant: one row per item; text_key is the text without case and extra spaces, to find an open item of the same text.
CREATE TABLE shopping_item
(
    id                 UUID PRIMARY KEY,
    text               TEXT        NOT NULL,
    text_key           TEXT        NOT NULL,
    quantity           INTEGER     NOT NULL,
    checked            BOOLEAN     NOT NULL,
    checked_date       TIMESTAMPTZ,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);

CREATE INDEX shopping_item_open ON shopping_item (checked, text_key);
