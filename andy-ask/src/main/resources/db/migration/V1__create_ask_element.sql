-- The read model of the questions to Andy: one row per task, note, appointment, alert and project, as its last event described it.
CREATE TABLE ask_element (
    id UUID PRIMARY KEY,
    kind VARCHAR(20) NOT NULL,
    area VARCHAR(20) NOT NULL,
    title TEXT NOT NULL,
    body TEXT,
    status VARCHAR(20) NOT NULL,
    active BOOLEAN NOT NULL,
    due_date TIMESTAMP WITH TIME ZONE,
    start_date TIMESTAMP WITH TIME ZONE,
    end_date TIMESTAMP WITH TIME ZONE,
    all_day BOOLEAN NOT NULL,
    location TEXT,
    project_id UUID,
    tags TEXT[] NOT NULL,
    element_version BIGINT NOT NULL,
    created_date TIMESTAMP WITH TIME ZONE NOT NULL,
    changed_date TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX ask_element_area_kind_idx ON ask_element (area, kind, active);
CREATE INDEX ask_element_project_idx ON ask_element (project_id);
CREATE INDEX ask_element_tags_idx ON ask_element USING GIN (tags);
