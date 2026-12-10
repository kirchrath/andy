-- Elements and inputs that come from a source: the source, the entry in it and sender and subject of an email.
ALTER TABLE task ADD COLUMN origin_source_id UUID;
ALTER TABLE appointment ADD COLUMN origin_source_id UUID;
ALTER TABLE note ADD COLUMN origin_source_id UUID;

ALTER TABLE input ADD COLUMN source_id UUID;
ALTER TABLE input ADD COLUMN external_id TEXT;
ALTER TABLE input ADD COLUMN origin_from TEXT;
ALTER TABLE input ADD COLUMN origin_subject TEXT;

-- A mail read again (e.g. after a change of UIDVALIDITY) is no new input.
CREATE UNIQUE INDEX input_source_external ON input (source_id, external_id) WHERE source_id IS NOT NULL;
