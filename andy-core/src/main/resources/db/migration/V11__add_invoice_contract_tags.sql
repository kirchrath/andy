-- Tags of invoices and contracts, like those of the other elements (see V8).
ALTER TABLE invoice_element ADD COLUMN tags TEXT[] NOT NULL DEFAULT '{}';
ALTER TABLE invoice_element ALTER COLUMN tags DROP DEFAULT;
ALTER TABLE contract_element ADD COLUMN tags TEXT[] NOT NULL DEFAULT '{}';
ALTER TABLE contract_element ALTER COLUMN tags DROP DEFAULT;
