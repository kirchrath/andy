-- Where the input of an element came from; sender and subject only for emails.
ALTER TABLE outbound_event ADD COLUMN origin_source TEXT;
ALTER TABLE outbound_event ADD COLUMN origin_from TEXT;
ALTER TABLE outbound_event ADD COLUMN origin_subject TEXT;
