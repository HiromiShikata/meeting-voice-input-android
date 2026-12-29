#!/usr/bin/env bash
set -euo pipefail

unfixed_commit=5034606fa7c1fa997bbb9d6f9eb628158e6d0b10
test_commit=6027b769bb7b5405985225ed612ae6be26bc6e0e
test_path=app/src/test/java/com/hiromishikata/meetingvoiceinput/adapter/accessibility/DictationAccessibilityServiceAudioReplayTest.kt

git fetch -q origin "$unfixed_commit" "$test_commit"
source_dir="$RUNNER_TEMP/replay-test-only"
git worktree add -q "$source_dir" "$unfixed_commit"
git show "$test_commit:$test_path" > "$source_dir/$test_path"
cd "$source_dir"
if ./gradlew --no-daemon --init-script "$GITHUB_WORKSPACE/scripts/maven-central-mirror.init.gradle" \
  :app:testDebugUnitTest --tests '*DictationAccessibilityServiceAudioReplayTest'; then
  echo "The test passed against the unfixed code"
  exit 1
fi
grep -h '<testcase\|<failure' app/build/test-results/testDebugUnitTest/*DictationAccessibilityServiceAudioReplayTest.xml
