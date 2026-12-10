-- Tells whether an element changed since the last read, for sources that are read as a whole.
ALTER TABLE source_element ADD COLUMN content_hash TEXT;
