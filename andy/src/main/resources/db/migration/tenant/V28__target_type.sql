-- A target is a CalDAV calendar or, connected at Google, the calendar or the task list of a Google account (no address or
-- password of its own, the refresh token takes the place of the password).
ALTER TABLE target ADD COLUMN type TEXT NOT NULL DEFAULT 'CALDAV';
ALTER TABLE target ALTER COLUMN url DROP NOT NULL;
ALTER TABLE target ALTER COLUMN username DROP NOT NULL;
ALTER TABLE target ALTER COLUMN password DROP NOT NULL;
-- The id the target gave the element, where it is not made from the id of the element (Google Tasks).
ALTER TABLE target_sync ADD COLUMN external_id TEXT;
