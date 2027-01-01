---
created: 2026-12-31
updated: 2027-01-01
---
# Uwezo S1 and S2 access matrix

| Field | Value |
|---|---|
| Document type | Access matrix |
| Version | 1.1 |
| Status | Draft |
| Owner | Camline |
| Last updated | 2027-01-01 |
| Related documents | `openapi.yaml` in this folder |
| Prerequisites | Cookie session, `S1` and `S2` endpoints |
| Revision summary | Added `S2` profile, Consent, and sandbox institution portal access rules. |

Default deny applies. Owner queries scope by `session.owner_id`. Institution portal queries scope by `session.institution_id` and live Consent.

| Actor | Resource / Action | Ownership rule | Denial status | Audit event |
|---|---|---|---|---|
| Anonymous | `POST /api/auth/register` | Public register | `422` on rule fail | `auth.register` |
| Anonymous | `POST /api/auth/login` | Public login (owner or institution) | `401` | `auth.login` |
| MSME owner | `GET /api/businesses` | `business.owner_id == session.owner_id` | `401` | `business.list` |
| MSME owner | `POST /api/businesses` | Session owner creates own Business | `401` / `403` | `business.create` |
| MSME owner | Connection routes | Connection Business belongs to session owner | `403` / `404` | `connection.write` |
| MSME owner | Category list | Category Business belongs to session owner | `403` / `404` | `category.read` |
| MSME owner | Transaction routes | Transaction Business belongs to session owner | `403` / `404` | `transaction.read` |
| MSME owner | Cash flow, health, dashboard | Business belongs to session owner | `403` / `404` | `period.read` |
| MSME owner | Profile generate, list, get | Profile Business belongs to session owner | `403` / `404` | `profile.write` / `profile.read` |
| MSME owner | Institution catalog | Signed-in `MSME_OWNER` only | `401` / `403` | `institution.list` |
| MSME owner | Consent grant, list, revoke | Consent Business belongs to session owner | `403` / `404` / `409` | `consent.grant` / `consent.revoke` |
| Sandbox provider | Callback routes | Secret header and live connection | `401` / `404` / `422` | `ingest.callback` |
| Financial institution | `GET /api/portal/profiles` | Live Consent names `session.institution_id` | `401` / `403` | `portal.list` |
| Financial institution | `GET /api/portal/profiles/{id}` | Live Consent names `session.institution_id` and `profile_id` | `403` (`consent-required`) | `portal.read` |
| Financial institution | `S1` Transaction or owner routes | Institution reads no Transactions or owner routes | `403` | `authz.denied` |
| Financial institution | Consent grant or revoke | Only `MSME_OWNER` grants or revokes Consent | `403` | `authz.denied` |
| System administrator | `S1` owner resources | Admin does not use `S1` owner routes | `403` | `authz.denied` |
| System administrator | Consent grant or revoke | Admin never grants or revokes Consent (`BR-14`) | `403` | `authz.denied` |

`J8` admin routes stay out until Slice `S3`.
