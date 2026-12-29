#!/usr/bin/env bash
set -euo pipefail

git fetch -q origin fix/dictation-no-lost-audio
source_dir="$RUNNER_TEMP/unit-failures"
git worktree add -q "$source_dir" FETCH_HEAD
cd "$source_dir"
git rev-parse HEAD
./gradlew --no-daemon --init-script "$GITHUB_WORKSPACE/scripts/maven-central-mirror.init.gradle" \
  :app:testDebugUnitTest || true
for report in app/build/test-results/testDebugUnitTest/*.xml; do
  grep -A40 '<failure' "$report" | head -60 || true
done
