-- There are no tenants yet that would need a data key afterwards.
ALTER TABLE tenant ADD COLUMN data_key TEXT NOT NULL;
