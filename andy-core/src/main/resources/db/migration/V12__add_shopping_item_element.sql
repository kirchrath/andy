CREATE TABLE shopping_item_element
(
    id                 UUID PRIMARY KEY,
    outbound_event_id  UUID        NOT NULL UNIQUE REFERENCES outbound_event (id),
    name               TEXT        NOT NULL,
    quantity           NUMERIC,
    unit               TEXT,
    category           TEXT,
    note               TEXT,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    version            BIGINT      NOT NULL
);
