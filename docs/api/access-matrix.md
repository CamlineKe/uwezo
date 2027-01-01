---
created: 2026-12-31
updated: 2026-12-31
---
# Uwezo S1 access matrix

| Field | Value |
|---|---|
| Document type | Access matrix |
| Version | 1.0 |
| Status | Draft |
| Owner | Camline |
| Last updated | 2026-12-31 |
| Related documents | `openapi.yaml` in this folder |
| Prerequisites | Cookie session and `S1` endpoints |
| Revision summary | Stage X gap write requires `X-Sandbox-Secret` on callbacks. |

Default deny applies. Owner queries scope by the session owner id.

| Actor | Resource / Action | Ownership rule | Denial status | Audit event |
|---|---|---|---|---|
| Anonymous | `POST /api/auth/register` | Public register | `422` on rule fail | `auth.register` |
| Anonymous | `POST /api/auth/login` | Public login | `401` | `auth.login` |
| MSME owner | `GET /api/businesses` | `business.owner_id == session.owner_id` | `401` | `business.list` |
| MSME owner | `POST /api/businesses` | Session owner creates own Business | `401` / `403` | `business.create` |
| MSME owner | Connection routes | Connection Business belongs to session owner | `403` / `404` | `connection.write` |
| MSME owner | Category list | Category Business belongs to session owner | `403` / `404` | `category.read` |
| MSME owner | Transaction routes | Transaction Business belongs to session owner | `403` / `404` | `transaction.read` |
| MSME owner | Cash flow, health, dashboard | Business belongs to session owner | `403` / `404` | `period.read` |
| Sandbox provider | Callback routes | Secret header and live connection | `401` / `404` / `422` | `ingest.callback` |
| System administrator | `S1` owner resources | Admin does not use `S1` owner routes | `403` | `authz.denied` |
| Financial institution | `S1` Transaction resources | Institution reads no Transactions | `403` | `authz.denied` |
| Financial institution | Profile consume | Out of `S1`. Stays J7 | `403` | `authz.denied` |

J6 to J8 routes stay out of this matrix write.
