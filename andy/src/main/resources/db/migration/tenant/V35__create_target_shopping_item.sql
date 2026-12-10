-- The open items of the shopping list as the targets get them, so that a new target of the kind SHOPPING can be filled at once.
CREATE TABLE target_shopping_item
(
    id           UUID PRIMARY KEY,
    item_version BIGINT NOT NULL,
    content      TEXT   NOT NULL,
    version      BIGINT NOT NULL
);
