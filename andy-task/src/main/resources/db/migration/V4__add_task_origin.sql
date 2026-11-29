-- Where the input of the task came from; sender and subject only for emails.
ALTER TABLE task ADD COLUMN origin_source TEXT;
ALTER TABLE task ADD COLUMN origin_from TEXT;
ALTER TABLE task ADD COLUMN origin_subject TEXT;
