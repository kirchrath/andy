-- Mails of a source that match one of these texts (sender, subject, body; case ignored) are not analysed and are counted.
ALTER TABLE source ADD COLUMN excluded_senders TEXT[] NOT NULL DEFAULT '{}';
ALTER TABLE source ADD COLUMN excluded_subjects TEXT[] NOT NULL DEFAULT '{}';
ALTER TABLE source ADD COLUMN excluded_texts TEXT[] NOT NULL DEFAULT '{}';
ALTER TABLE source_cursor ADD COLUMN skipped_mails BIGINT NOT NULL DEFAULT 0;
