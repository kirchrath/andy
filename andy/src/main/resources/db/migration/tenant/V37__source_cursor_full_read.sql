-- When a calendar was last read as a whole (without a sync token), so series are resolved again from time to time.
ALTER TABLE source_cursor ADD COLUMN full_read_at TIMESTAMPTZ;
