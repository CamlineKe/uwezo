CREATE TABLE financial_institution (
    id UUID PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    name TEXT NOT NULL
);

CREATE TABLE institution_account (
    id UUID PRIMARY KEY,
    email TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    institution_id UUID NOT NULL REFERENCES financial_institution (id) ON DELETE RESTRICT,
    role TEXT NOT NULL CHECK (role = 'FINANCIAL_INSTITUTION')
);

CREATE TABLE financing_readiness_profile (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES business (id) ON DELETE RESTRICT,
    business_name TEXT NOT NULL,
    period TEXT NOT NULL CHECK (period IN ('day', 'week', 'month')),
    transaction_count INTEGER NOT NULL CHECK (transaction_count >= 0),
    inflows NUMERIC(19, 4) NOT NULL,
    outflows NUMERIC(19, 4) NOT NULL,
    net NUMERIC(19, 4) NOT NULL,
    liquidity NUMERIC(19, 4),
    stability NUMERIC(10, 4),
    revenue_consistency NUMERIC(10, 4),
    expense_sustainability NUMERIC(10, 4),
    debt_burden NUMERIC(10, 4),
    status TEXT NOT NULL CHECK (status IN ('Incomplete', 'Generated')),
    generated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX financing_readiness_profile_business_generated_at_idx
    ON financing_readiness_profile (business_id, generated_at DESC);

CREATE TABLE consent (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES business (id) ON DELETE RESTRICT,
    profile_id UUID NOT NULL REFERENCES financing_readiness_profile (id) ON DELETE RESTRICT,
    institution_id UUID NOT NULL REFERENCES financial_institution (id) ON DELETE RESTRICT,
    purpose TEXT NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('Live', 'Expired', 'Revoked')),
    granted_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    CHECK (expires_at > granted_at)
);

CREATE UNIQUE INDEX uq_consent_live
    ON consent (profile_id, institution_id)
    WHERE status = 'Live';
