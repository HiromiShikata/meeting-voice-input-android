#!/usr/bin/env bash
set -euo pipefail

test_commit=d6577d8e724ddddc3bf6401dc28de5ad278f2595
new_signature_tests=(
  app/src/test/java/com/hiromishikata/meetingvoiceinput/adapter/accessibility/SessionFeederAudioReplayTest.kt
  app/src/test/java/com/hiromishikata/meetingvoiceinput/domain/DictationFlowAudioReplayTest.kt
)

git fetch -q origin "$test_commit"
source_dir="$RUNNER_TEMP/replay-test-only"
git worktree add -q "$source_dir" "$test_commit"
cd "$source_dir"
rm "${new_signature_tests[@]}"
if ./gradlew --no-daemon --init-script "$GITHUB_WORKSPACE/scripts/maven-central-mirror.init.gradle" \
  :app:testDebugUnitTest --tests '*DictationAccessibilityServiceAudioReplayTest'; then
  echo "The test passed against the unfixed code"
  exit 1
fi
grep -h '<testcase\|<failure' app/build/test-results/testDebugUnitTest/*DictationAccessibilityServiceAudioReplayTest.xml
