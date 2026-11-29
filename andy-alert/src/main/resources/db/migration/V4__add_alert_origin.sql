-- Where the input of the alert came from; sender and subject only for emails.
ALTER TABLE alert ADD COLUMN origin_source TEXT;
ALTER TABLE alert ADD COLUMN origin_from TEXT;
ALTER TABLE alert ADD COLUMN origin_subject TEXT;
