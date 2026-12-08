-- The graph of the tenant: elements and projects (id of the element or project) and the hubs tag and day (id derived from name or
-- date). The edges connect an element to its project, its tags, its day and an invoice to its contract.
CREATE TABLE graph_node
(
    id              UUID PRIMARY KEY,
    kind            TEXT        NOT NULL,
    label           TEXT        NOT NULL,
    status          TEXT,
    active          BOOLEAN     NOT NULL,
    day             DATE,
    until           TIMESTAMPTZ,
    element_version BIGINT      NOT NULL,
    changed_date    TIMESTAMPTZ NOT NULL
);

CREATE INDEX graph_node_kind ON graph_node (kind);
CREATE INDEX graph_node_changed ON graph_node (changed_date DESC);

CREATE TABLE graph_edge
(
    id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    from_id UUID NOT NULL,
    to_id   UUID NOT NULL,
    kind    TEXT NOT NULL,
    CONSTRAINT graph_edge_unique UNIQUE (from_id, to_id, kind)
);

CREATE INDEX graph_edge_to ON graph_edge (to_id);
