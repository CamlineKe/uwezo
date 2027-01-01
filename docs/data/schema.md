---
created: 2026-12-31
updated: 2027-01-01
---
# Uwezo S1 and S2 schema

| Field | Value |
|---|---|
| Document type | Physical schema |
| Version | 1.1 |
| Status | Draft |
| Owner | Camline |
| Last updated | 2027-01-01 |
| Related documents | Uwezo dock LLD state-and-stores note |
| Prerequisites | Stage 2 cardinalities, Stage 4b `S1` and `S2` rules |
| Revision summary | Stage 7 `S2` adds institution, snapshot profile, and Consent tables. |

The Uwezo planning dock is `/home/camline/Documents/Obsidian/projects/uwezo-notes`.

This schema covers Slice `S1` and Slice `S2`. Admin tables stay out until `S3`.

## Tables

Money uses `NUMERIC(19, 4)`.

| Table | Purpose |
|---|---|
| `msme_owner` | Register and log-in record. Password hash. Role `MSME_OWNER` |
| `business` | One owner Business record |
| `financial_provider` | Named sandbox provider |
| `account` | Owner account at one Financial provider |
| `provider_connection` | Business link to one provider and one Account |
| `category` | Owner label for one Business |
| `transaction` | Normalized ingested event |
| `financial_institution` | Named sandbox Financial institution (`S2`) |
| `institution_account` | Sandbox institution portal login bound to one institution (`S2`) |
| `financing_readiness_profile` | Immutable typed profile snapshot (`S2`) |
| `consent` | Owner share grant for one profile and one institution (`S2`) |

Cash flow and Indicators are computed. They have no store table.

## Columns and constraints

### `msme_owner`

| Column | Type | Constraint |
|---|---|---|
| `id` | `UUID` | PK |
| `email` | `TEXT` | `NOT NULL`, `UNIQUE` |
| `password_hash` | `TEXT` | `NOT NULL` |
| `role` | `TEXT` | `NOT NULL`, `CHECK (role = 'MSME_OWNER')` |

### `business`

| Column | Type | Constraint |
|---|---|---|
| `id` | `UUID` | PK |
| `owner_id` | `UUID` | `NOT NULL`, FK `msme_owner(id)` `ON DELETE RESTRICT` |
| `name` | `TEXT` | `NOT NULL` |

### `financial_provider`

| Column | Type | Constraint |
|---|---|---|
| `id` | `UUID` | PK |
| `code` | `TEXT` | `NOT NULL`, `UNIQUE` |
| `name` | `TEXT` | `NOT NULL` |

### `account`

| Column | Type | Constraint |
|---|---|---|
| `id` | `UUID` | PK |
| `provider_id` | `UUID` | `NOT NULL`, FK `financial_provider(id)` `ON DELETE RESTRICT` |
| `account_ref` | `TEXT` | `NOT NULL` |

`UNIQUE (provider_id, account_ref)`.

### `provider_connection`

| Column | Type | Constraint |
|---|---|---|
| `id` | `UUID` | PK |
| `business_id` | `UUID` | `NOT NULL`, FK `business(id)` `ON DELETE RESTRICT` |
| `provider_id` | `UUID` | `NOT NULL`, FK `financial_provider(id)` `ON DELETE RESTRICT` |
| `account_id` | `UUID` | `NOT NULL`, FK `account(id)` `ON DELETE RESTRICT` |
| `status` | `TEXT` | `NOT NULL`, `CHECK` in `Connected`, `Stale`, `Disconnected` |

### `category`

| Column | Type | Constraint |
|---|---|---|
| `id` | `UUID` | PK |
| `business_id` | `UUID` | `NOT NULL`, FK `business(id)` `ON DELETE RESTRICT` |
| `name` | `TEXT` | `NOT NULL` |

`UNIQUE (business_id, name)`.

### `transaction`

| Column | Type | Constraint |
|---|---|---|
| `id` | `UUID` | PK |
| `business_id` | `UUID` | `NOT NULL`, FK `business(id)` `ON DELETE RESTRICT` |
| `provider_connection_id` | `UUID` | `NOT NULL`, FK `provider_connection(id)` `ON DELETE RESTRICT` |
| `amount` | `NUMERIC(19, 4)` | `NOT NULL`, `CHECK (amount > 0)` |
| `direction` | `TEXT` | `NOT NULL`, `CHECK` in `inflow`, `outflow` |
| `occurred_at` | `TIMESTAMPTZ` | `NOT NULL` |
| `callback_reference` | `TEXT` | `NOT NULL` |
| `category_id` | `UUID` | FK `category(id)` `ON DELETE SET NULL` |

Unique ingest key: `UNIQUE (provider_connection_id, callback_reference)`.

Index period reads on `(business_id, occurred_at)`.

### `financial_institution` (`S2`)

| Column | Type | Constraint |
|---|---|---|
| `id` | `UUID` | PK |
| `code` | `TEXT` | `NOT NULL`, `UNIQUE` |
| `name` | `TEXT` | `NOT NULL` |

Seed two sandbox institutions (`SANDBOX_BANK`, `SANDBOX_SACCO`).

### `institution_account` (`S2`)

| Column | Type | Constraint |
|---|---|---|
| `id` | `UUID` | PK |
| `email` | `TEXT` | `NOT NULL`, `UNIQUE` |
| `password_hash` | `TEXT` | `NOT NULL` |
| `institution_id` | `UUID` | `NOT NULL`, FK `financial_institution(id)` `ON DELETE RESTRICT` |
| `role` | `TEXT` | `NOT NULL`, `CHECK (role = 'FINANCIAL_INSTITUTION')` |

Keeps `msme_owner` and `S1` tests untouched. Binds every portal login to one institution (`BR-35`).

### `financing_readiness_profile` (`S2`)

| Column | Type | Constraint |
|---|---|---|
| `id` | `UUID` | PK |
| `business_id` | `UUID` | `NOT NULL`, FK `business(id)` `ON DELETE RESTRICT` |
| `business_name` | `TEXT` | `NOT NULL` |
| `period` | `TEXT` | `NOT NULL`, `CHECK` in `day`, `week`, `month` |
| `transaction_count` | `INTEGER` | `NOT NULL`, `CHECK (transaction_count >= 0)` |
| `inflows` | `NUMERIC(19, 4)` | `NOT NULL` |
| `outflows` | `NUMERIC(19, 4)` | `NOT NULL` |
| `net` | `NUMERIC(19, 4)` | `NOT NULL` |
| `liquidity` | `NUMERIC(19, 4)` | nullable (`N/A (Missing)` when null) |
| `stability` | `NUMERIC(10, 4)` | nullable (`N/A (Missing)` when null) |
| `revenue_consistency` | `NUMERIC(10, 4)` | nullable (`N/A (Missing)` when null) |
| `expense_sustainability` | `NUMERIC(10, 4)` | nullable (`N/A (Missing)` when null) |
| `debt_burden` | `NUMERIC(10, 4)` | nullable (always null until debt source exists) |
| `status` | `TEXT` | `NOT NULL`, `CHECK` in `Incomplete`, `Generated` |
| `generated_at` | `TIMESTAMPTZ` | `NOT NULL` |

Snapshots are immutable (`BR-20`, `BR-32`). Index Business history on `(business_id, generated_at DESC)`.

### `consent` (`S2`)

| Column | Type | Constraint |
|---|---|---|
| `id` | `UUID` | PK |
| `business_id` | `UUID` | `NOT NULL`, FK `business(id)` `ON DELETE RESTRICT` |
| `profile_id` | `UUID` | `NOT NULL`, FK `financing_readiness_profile(id)` `ON DELETE RESTRICT` |
| `institution_id` | `UUID` | `NOT NULL`, FK `financial_institution(id)` `ON DELETE RESTRICT` |
| `purpose` | `TEXT` | `NOT NULL` |
| `status` | `TEXT` | `NOT NULL`, `CHECK` in `Live`, `Expired`, `Revoked` |
| `granted_at` | `TIMESTAMPTZ` | `NOT NULL` |
| `expires_at` | `TIMESTAMPTZ` | `NOT NULL`, `CHECK (expires_at > granted_at)` |
| `revoked_at` | `TIMESTAMPTZ` | nullable |

Partial unique index: `CREATE UNIQUE INDEX uq_consent_live ON consent (profile_id, institution_id) WHERE status = 'Live';`

## `erDiagram`

```mermaid
erDiagram
    MSME_OWNER ||--o{ BUSINESS : owns
    BUSINESS ||--o{ PROVIDER_CONNECTION : has
    FINANCIAL_PROVIDER ||--o{ PROVIDER_CONNECTION : used_by
    ACCOUNT ||--o{ PROVIDER_CONNECTION : used_by
    FINANCIAL_PROVIDER ||--o{ ACCOUNT : holds
    PROVIDER_CONNECTION ||--o{ TRANSACTION : yields
    BUSINESS ||--o{ TRANSACTION : records
    BUSINESS ||--o{ CATEGORY : labels
    CATEGORY ||--o{ TRANSACTION : tags
    BUSINESS ||--o{ FINANCING_READINESS_PROFILE : snapshots
    BUSINESS ||--o{ CONSENT : scopes
    FINANCING_READINESS_PROFILE ||--o{ CONSENT : shares
    FINANCIAL_INSTITUTION ||--o{ CONSENT : receives
    FINANCIAL_INSTITUTION ||--o{ INSTITUTION_ACCOUNT : authenticates
```

## Ingest write

Insert the Transaction with the unique ingest key.

On unique conflict, return the existing row. Do not update ingested fields.

## Consent grant write (`S2`)

1. Open one short database transaction.
2. Mark rows `Expired` where `profile_id`, `institution_id`, `status = 'Live'`, and `expires_at <= now()`.
3. Insert the new `Consent` with `status = 'Live'`.
4. On `uq_consent_live` conflict, return `409 Conflict` (`consent-conflict`).

Derive effective status on every read and portal consume: `Revoked` if `revoked_at` is set, else `Expired` if `expires_at <= now()`, else `Live`.

**Basis:** `Decided by:` BR-01, BR-02, BR-27, NFR-02, BR-32 to BR-35, Stage 7 `S2` choices `2A` and `3A`
