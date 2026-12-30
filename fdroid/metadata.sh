#!/usr/bin/env bash
# Generate the initial fdroiddata entry from a published 0.RUN.0 tag.
set -euo pipefail
if [[ ! ${1:-} =~ ^0\.([1-9][0-9]*)\.0$ ]]; then
    echo "Expected a release tag such as 0.123.0" >&2
    exit 1
fi
code=$((1000 + BASH_REMATCH[1]))
commit=$(git rev-parse --verify "refs/tags/$1^{commit}")
cat <<EOF_METADATA
Categories:
  - Notification
License: GPL-3.0-or-later
SourceCode: https://github.com/agross/monostrip
IssueTracker: https://github.com/agross/monostrip/issues

AutoName: MonoStrip

RepoType: git
Repo: https://github.com/agross/monostrip.git
Binaries: https://github.com/agross/monostrip/releases/download/%v/monostrip-%v-fdroid.apk

Builds:
  - versionName: $1
    versionCode: $code
    commit: $commit
    subdir: app
    gradle:
      - fdroid
    srclibs:
      - reproducible-apk-tools@v0.3.1
    prebuild: echo "ciRunNumber=\$((\$\$VERCODE\$\$ - 1000))" >> ../gradle.properties
    postbuild:
      - \$\$reproducible-apk-tools\$\$/zipalign.py --pad-like-apksigner --replace 4 \$\$OUT\$\$
        \$\$OUT\$\$.aligned
      - mv \$\$OUT\$\$.aligned \$\$OUT\$\$

AllowedAPKSigningKeys: 78cbf017ab211b992050be2132da2f322459d7520fa0328782247cc5dd084ad3

AutoUpdateMode: Version
UpdateCheckMode: Tags ^0\.[1-9][0-9]*\.0$
VercodeOperation:
  - 1000 + %c
UpdateCheckData: '|^0\.([0-9]+)\.0$||'
CurrentVersion: $1
CurrentVersionCode: $code
EOF_METADATA
