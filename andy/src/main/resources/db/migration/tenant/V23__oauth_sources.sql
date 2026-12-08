-- A source that signs in with OAuth has no password until the member connected it (the refresh token is stored in its place).
ALTER TABLE source ALTER COLUMN password DROP NOT NULL;
