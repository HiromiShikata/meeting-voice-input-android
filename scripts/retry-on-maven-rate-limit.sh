#!/usr/bin/env bash
set -o pipefail

log_file=$1
shift
for attempt in 1 2 3; do
  "$@" 2>&1 | tee "$log_file" && exit 0
  if ! grep -q 'status code 429' "$log_file"; then
    exit 1
  fi
  if [ "$attempt" -eq 3 ]; then
    exit 1
  fi
  echo "Maven Central returned HTTP 429 (attempt $attempt); retrying in ${RETRY_DELAY_SECONDS:-60} seconds" >&2
  sleep "${RETRY_DELAY_SECONDS:-60}"
done
