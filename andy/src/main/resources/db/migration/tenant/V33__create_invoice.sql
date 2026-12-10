-- The invoices of the tenant; contract_id is the contract an invoice belongs to (no foreign key: the modules are independent).
CREATE TABLE invoice
(
    id                 UUID PRIMARY KEY,
    sender             TEXT        NOT NULL,
    invoice_number     TEXT,
    amount             NUMERIC(14, 2),
    currency           TEXT,
    invoice_date       DATE,
    due_date           DATE,
    contract_id        UUID,
    status             TEXT        NOT NULL,
    paid_date          DATE,
    triggered_by       TEXT,
    edited             BOOLEAN     NOT NULL,
    created_date       TIMESTAMPTZ NOT NULL,
    last_modified_date TIMESTAMPTZ NOT NULL,
    created_by         TEXT        NOT NULL,
    last_modified_by   TEXT        NOT NULL,
    version            BIGINT      NOT NULL
);

CREATE INDEX invoice_contract ON invoice (contract_id);
