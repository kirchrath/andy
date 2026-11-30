-- The IMAP accounts and watched directories the user sets up in the local edition (passwords are not stored here).
CREATE TABLE mail_account_setting
(
    id                 UUID PRIMARY KEY,
    name               TEXT        NOT NULL UNIQUE,
    username           TEXT        NOT NULL,
    host               TEXT        NOT NULL,
    port               INTEGER     NOT NULL,
    folder             TEXT        NOT NULL,
    area               TEXT        NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    version            BIGINT      NOT NULL
);

CREATE TABLE mail_directory_setting
(
    id                 UUID PRIMARY KEY,
    name               TEXT        NOT NULL UNIQUE,
    path               TEXT        NOT NULL,
    area               TEXT        NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    version            BIGINT      NOT NULL
);
