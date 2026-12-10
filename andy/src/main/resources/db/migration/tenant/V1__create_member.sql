CREATE TABLE member
(
    id                 UUID PRIMARY KEY,
    email              TEXT,
    first_name         TEXT,
    last_name          TEXT,
    role               TEXT        NOT NULL,
    status             TEXT        NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    version            BIGINT      NOT NULL
);

CREATE INDEX member_email ON member (email);
