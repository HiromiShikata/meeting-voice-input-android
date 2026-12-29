#!/usr/bin/env bash
set -euo pipefail

test_commit=eb7ac24da7537c69d0319903e13240ecd92507ad

fixture_commit=d61a893f54bca26912957c06b89040b4d0b45834
test_path=app/src/test/java/com/hiromishikata/meetingvoiceinput/adapter/accessibility/DictationAccessibilityServiceUserEditTest.kt

git fetch -q origin "$test_commit" "$fixture_commit"
source_dir="$RUNNER_TEMP/test-only"
git worktree add -q "$source_dir" "$test_commit"
git show "$fixture_commit:$test_path" > "$source_dir/$test_path"
cd "$source_dir"
if ./gradlew --no-daemon --init-script "$GITHUB_WORKSPACE/scripts/maven-central-mirror.init.gradle" \
  :app:testDebugUnitTest --tests '*DictationAccessibilityServiceUserEditTest'; then
  echo "The tests passed against the unfixed code"
  exit 1
fi
grep -h '<testcase\|<failure' app/build/test-results/testDebugUnitTest/*DictationAccessibilityServiceUserEditTest.xml
