# Codefreaks

Codefreaks is a monorepo for the Scam Message Checker Android app and its shared redacted-message contract.

## Repository layout

- `privacy-gate/` contains the privacy firewall specification, policy, and shared test vectors.

- `android/` — native Kotlin Android app. Phase 1 builds an on-device scan pipeline and emits only the redacted contract.
- `web/` — reserved for the teammate's work; currently a placeholder.
- `contract/` — versioned JSON Schema, synthetic examples, and test-vector documentation shared by clients and servers.
- `docs/` — project-level documentation.

See each directory's README for its local guidance.
