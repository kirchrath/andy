CREATE TABLE tenant (
    id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    max_file_size_bytes BIGINT NOT NULL,
    owner_email VARCHAR(254) NOT NULL,
    note VARCHAR(2000),
    status VARCHAR(30) NOT NULL,
    delete_after TIMESTAMP WITH TIME ZONE,
    created_date TIMESTAMP WITH TIME ZONE NOT NULL,
    last_modified_date TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL
);
