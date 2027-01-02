#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
exec ./gradlew testGithubDebugUnitTest testFdroidDebugUnitTest lintGithubDebug lintFdroidDebug assembleTheme
