-- Where the input of the appointment came from; sender and subject only for emails.
ALTER TABLE appointment ADD COLUMN origin_source TEXT;
ALTER TABLE appointment ADD COLUMN origin_from TEXT;
ALTER TABLE appointment ADD COLUMN origin_subject TEXT;
