#!/usr/bin/env bash
set -euo pipefail

unfixed_commit=035a7119fbaaa4f9396c717d63ab8da769099701
test_commit=114f02fcbe9009a177e5c76b884b80aa9cca564f
test_path=app/src/test/java/com/hiromishikata/meetingvoiceinput/domain/DictationCallbackOrderTest.kt
row=same-partial-and-result-across-sessions

git fetch -q origin "$unfixed_commit" "$test_commit"
source_dir="$RUNNER_TEMP/unfixed"
git worktree add -q "$source_dir" "$unfixed_commit"
git show "$test_commit:$test_path" > "$source_dir/$test_path"
sed -i "/Row(\"/{/\"$row\"/!d}" "$source_dir/$test_path"
grep 'Row("' "$source_dir/$test_path"

cd "$source_dir"
if ./gradlew --no-daemon --init-script "$GITHUB_WORKSPACE/scripts/maven-central-mirror.init.gradle" \
  :app:testDebugUnitTest --tests '*DictationCallbackOrderTest'; then
  echo "The row passed against the unfixed code"
  exit 1
fi
grep -h -A4 '<failure' app/build/test-results/testDebugUnitTest/*DictationCallbackOrderTest.xml
