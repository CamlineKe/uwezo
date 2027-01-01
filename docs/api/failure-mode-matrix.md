---
created: 2026-12-31
updated: 2027-01-01
---
# Uwezo S1 and S2 failure-mode matrix

| Field | Value |
|---|---|
| Document type | Failure-mode matrix |
| Version | 1.1 |
| Status | Draft |
| Owner | Camline |
| Last updated | 2027-01-01 |
| Related documents | `openapi.yaml` in this folder |
| Prerequisites | IR-01 to IR-09, stale provider, profile, and Consent rules |
| Revision summary | Added `S2` incomplete profile, consent-required, and duplicate live conflict rows. |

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
| Adapter callback wait expires | `ProviderStale` | reject | Keep last data and stale mark | AC-IR-05 |
| Generate profile with zero Transactions | none | `201` `status: Incomplete` | Show profile as Incomplete | AC-IR-07 |
| Institution reads profile with no live Consent | `ConsentRequiredException` | `consent-required` `403` | Keep share closed. State Consent required | AC-IR-08 |
| Institution reads expired or revoked Consent | `ConsentRequiredException` | `consent-required` `403` | Keep share closed. State Consent required | BR-09 |
| Duplicate live Consent grant | `ConsentConflictException` | `consent-conflict` `409` | Block second submit. Keep values | AC-IR-09 |
| Missing Consent purpose or duration | `ValidationException` | `validation` `400` / `422` | Show field errors. Keep values | BR-13 |
| Revoke already revoked or expired Consent | `ConsentConflictException` | `consent-conflict` `409` | Show effective status. Refresh list | BR-08 |
| Non-owner tries Consent grant or revoke | `ForbiddenException` | `forbidden` `403` | Block action. Keep current view | BR-14 |
| Institution reads another institution Consent | `ConsentRequiredException` | `consent-required` `403` | Keep share closed | BR-35 |
