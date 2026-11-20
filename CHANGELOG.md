# Changelog

## 0.1.0

First version.

- Age question before a player's first crate opening (ExcellentCrates), asked once and stored in SQLite.
- Players who answer "under 18" cannot open crates; they can use the key exchange (`/keyexchange`).
- Staff command `/crateagegate` (info, set, reset, reload).
- API for other plugins: the `CrateAgeGateApi` service and the `AgeAnsweredEvent`.
