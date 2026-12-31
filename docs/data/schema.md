---
created: 2026-12-31
updated: 2026-12-31
---
# Uwezo S1 schema

| Field | Value |
|---|---|
| Document type | Physical schema |
| Version | 1.0 |
| Status | Draft |
| Owner | Camline |
| Last updated | 2026-12-31 |
| Related documents | Uwezo dock LLD state-and-stores note |
| Prerequisites | Stage 2 cardinalities and Stage 4b `S1` rules |
| Revision summary | Stage 7 phase 5 wrote the `S1` physical schema. |

The Uwezo planning dock is `/home/camline/Documents/Obsidian/projects/uwezo-notes`.

This schema covers Slice `S1` only. Profile, Consent, and admin tables stay out.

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
```

## Ingest write

Insert the Transaction with the unique ingest key.

On unique conflict, return the existing row. Do not update ingested fields.

**Basis:** `Decided by:` BR-01, BR-02, BR-27, NFR-02, phase 5 steps 3 to 6
