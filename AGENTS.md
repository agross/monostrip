# Repository conventions

- Update affected OpenSpec requirements and scenarios with behavior changes. Update the TLA+ models when their assumptions or transitions change.
- Run `./test.sh`, `npm run validate:openspec` and `./docs/tla/check.sh` before publishing.
- Keep notification data, system diagnostics, device captures and signing material out of Git and logs.
- Write descriptive commit subjects without Conventional Commits prefixes.
