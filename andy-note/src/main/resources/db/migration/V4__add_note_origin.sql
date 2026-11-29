-- Where the input of the note came from; sender and subject only for emails.
ALTER TABLE note ADD COLUMN origin_source TEXT;
ALTER TABLE note ADD COLUMN origin_from TEXT;
ALTER TABLE note ADD COLUMN origin_subject TEXT;
