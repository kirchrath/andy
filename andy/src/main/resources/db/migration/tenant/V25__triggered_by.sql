ALTER TABLE input ADD COLUMN triggered_by TEXT;
ALTER TABLE task ADD COLUMN triggered_by TEXT;
ALTER TABLE appointment ADD COLUMN triggered_by TEXT;
ALTER TABLE note ADD COLUMN triggered_by TEXT;
