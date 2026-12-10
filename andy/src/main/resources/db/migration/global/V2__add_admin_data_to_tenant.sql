ALTER TABLE tenant
    ADD COLUMN max_file_size_bytes BIGINT,
    ADD COLUMN admin_version       BIGINT;
