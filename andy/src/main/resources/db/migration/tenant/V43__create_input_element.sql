CREATE TABLE input_element (
    id UUID PRIMARY KEY,
    input_id UUID NOT NULL,
    type VARCHAR(20) NOT NULL,
    title TEXT NOT NULL,
    position INTEGER NOT NULL,
    version BIGINT
);

CREATE INDEX input_element_input_id_idx ON input_element (input_id);
