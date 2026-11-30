-- The nodes of the graph: elements and projects (id of the element or project) and the hubs tag and day (id derived
-- from area and name or date). The edges connect an element to its project, its tags and its day.
CREATE TABLE graph_node (
    id UUID PRIMARY KEY,
    kind VARCHAR(20) NOT NULL,
    area VARCHAR(20) NOT NULL,
    label TEXT NOT NULL,
    status VARCHAR(20),
    active BOOLEAN NOT NULL,
    day DATE,
    until TIMESTAMP WITH TIME ZONE,
    element_version BIGINT NOT NULL,
    changed_date TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX graph_node_area_kind_idx ON graph_node (area, kind);
CREATE INDEX graph_node_changed_idx ON graph_node (changed_date DESC);

CREATE TABLE graph_edge (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    from_id UUID NOT NULL,
    to_id UUID NOT NULL,
    kind VARCHAR(20) NOT NULL,
    CONSTRAINT graph_edge_unique UNIQUE (from_id, to_id, kind)
);

CREATE INDEX graph_edge_to_idx ON graph_edge (to_id);
