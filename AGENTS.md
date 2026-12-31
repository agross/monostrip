# Agent Instructions

## Agent skills

### Issue tracker

Before issue work, read and follow `docs/agents/issue-tracker.md`.

## Repository conventions

- For every new or changed feature, add or update the OpenSpec specs in `openspec/specs/` and the TLA+ models in `docs/tla/` in the same commit as the code.
- When requirements or scenarios in `openspec/specs/` change, review their TLA+ coverage even if the headings stay the same. Update `docs/tla/README.md` and any affected models, TLC configurations, and conformance tests in the same commit. Explain exclusions in the coverage table.
- Before committing requirement changes, run `npm run validate:openspec` and `./docs/tla/check.sh`. The latter runs TLC and replays the lock policy against Kotlin.
- Before publishing, run `./test.sh`, `npm run validate:openspec` and `./docs/tla/check.sh`.
- Keep notification data, system diagnostics, device captures and signing material out of Git and logs.
- Write log message templates as fragments, not sentences.
- Log significant actions, especially calls to remote systems. Include the operation and target. On failure, log the cause and relevant non-sensitive details, even when a retry or fallback succeeds.
- Write plain, descriptive commit subjects without Conventional Commits prefixes such as `feat:` or `fix:`.
