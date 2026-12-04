# Contributing

Keep changes within the owning area (`android/`, `web/`, `contract/`, `privacy-gate/`, or `docs/`) unless a change intentionally spans the shared contract.

- Use synthetic message content only. Never commit real personal messages, screenshots, or unredacted OCR output.
- Do not add networking, analytics, or crash reporting to the Phase 1 Android app.
- Keep Android core logic in pure Kotlin packages where the build plan requires it.
- Update the schema version when making a breaking change to the shared JSON contract.
- Changes to `privacy-gate/policy/` or `privacy-gate/vectors/` affect every implementation; include a contract-impact note in the pull request.
- Run the checks for the area you changed and include their results in the pull request.

Use the pull request template to describe the change, verification, and contract impact.
