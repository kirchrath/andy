-- The instructions of the analysis that were applied to the shopping list, so that a delivery repeated by the event bus changes nothing.
CREATE TABLE shopping_instruction
(
    id      UUID PRIMARY KEY,
    version BIGINT NOT NULL
);
