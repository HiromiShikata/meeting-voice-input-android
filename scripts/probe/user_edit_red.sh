#!/usr/bin/env bash
set -euo pipefail

test_commit=eb7ac24da7537c69d0319903e13240ecd92507ad

git fetch -q origin "$test_commit"
source_dir="$RUNNER_TEMP/test-only"
git worktree add -q "$source_dir" "$test_commit"
cd "$source_dir"
if ./gradlew --no-daemon --init-script "$GITHUB_WORKSPACE/scripts/maven-central-mirror.init.gradle" \
  :app:testDebugUnitTest --tests '*DictationAccessibilityServiceUserEditTest'; then
  echo "The tests passed against the unfixed code"
  exit 1
fi
grep -h '<testcase\|<failure' app/build/test-results/testDebugUnitTest/*DictationAccessibilityServiceUserEditTest.xml
