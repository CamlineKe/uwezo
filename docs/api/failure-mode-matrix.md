---
created: 2026-12-31
updated: 2026-12-31
---
# Uwezo S1 failure-mode matrix

| Field | Value |
|---|---|
| Document type | Failure-mode matrix |
| Version | 1.0 |
| Status | Draft |
| Owner | Camline |
| Last updated | 2026-12-31 |
| Related documents | `openapi.yaml` in this folder |
| Prerequisites | IR-01 to IR-06 and stale provider rule |
| Revision summary | Stage X gap write adds sandbox secret denial. |

| Trigger | Domain exception | RFC 7807 type and status | UI recovery state | AC / Test ID |
|---|---|---|---|---|
| Register or login field missing | `ValidationException` | `validation` `400` | Show field errors. Keep values | AC-IR-01 |
| Connect missing Account or provider | `ConnectBlockedException` | `connect-blocked` `422` | Stop connect. Keep values | AC-IR-02 |
| View uncategorized Transaction | none | none | Keep the row visible | AC-IR-03 |
| Set Category | none | none | Save Category. Keep row visible | AC-IR-04 |
| Sandbox provider stale | `ProviderStale` | none on read | Show last data and stale mark | AC-IR-05 |
| Open Cash flow and health | none | none | Show totals. Omit Cash activity | AC-IR-06 |
| Duplicate Provider callback | none | `200` existing Transaction | No second row | AC-FR-05 |
| Missing or invalid session | `UnauthenticatedException` | `unauthenticated` `401` | Return to log in | AC-FR-01 |
| Owner reads another Business | `ForbiddenException` | `forbidden` `403` | Keep current view | NFR-01 |
| Missing CSRF header on mutate | `CsrfException` | `csrf` `403` | Retry after session refresh | NFR-01 |
| Missing or invalid sandbox secret | `UnauthenticatedException` | `unauthenticated` `401` | Callback is rejected | NFR-01 |

Adapter timeout failure stays To verify.
