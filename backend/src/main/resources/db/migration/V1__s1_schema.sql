CREATE TABLE msme_owner (
    id UUID PRIMARY KEY,
    email TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    role TEXT NOT NULL CHECK (role = 'MSME_OWNER')
);

CREATE TABLE business (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES msme_owner (id) ON DELETE RESTRICT,
    name TEXT NOT NULL
);

CREATE TABLE financial_provider (
    id UUID PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    name TEXT NOT NULL
);

CREATE TABLE account (
    id UUID PRIMARY KEY,
    provider_id UUID NOT NULL REFERENCES financial_provider (id) ON DELETE RESTRICT,
    account_ref TEXT NOT NULL,
    UNIQUE (provider_id, account_ref)
);

CREATE TABLE provider_connection (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES business (id) ON DELETE RESTRICT,
    provider_id UUID NOT NULL REFERENCES financial_provider (id) ON DELETE RESTRICT,
    account_id UUID NOT NULL REFERENCES account (id) ON DELETE RESTRICT,
    status TEXT NOT NULL CHECK (status IN ('Connected', 'Stale', 'Disconnected'))
);

CREATE TABLE category (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES business (id) ON DELETE RESTRICT,
    name TEXT NOT NULL,
    UNIQUE (business_id, name)
);

CREATE TABLE "transaction" (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES business (id) ON DELETE RESTRICT,
    provider_connection_id UUID NOT NULL REFERENCES provider_connection (id) ON DELETE RESTRICT,
    amount NUMERIC(19, 4) NOT NULL CHECK (amount > 0),
    direction TEXT NOT NULL CHECK (direction IN ('inflow', 'outflow')),
    occurred_at TIMESTAMPTZ NOT NULL,
    callback_reference TEXT NOT NULL,
    category_id UUID REFERENCES category (id) ON DELETE SET NULL,
    UNIQUE (provider_connection_id, callback_reference)
);

CREATE INDEX transaction_business_occurred_at_idx
    ON "transaction" (business_id, occurred_at);
