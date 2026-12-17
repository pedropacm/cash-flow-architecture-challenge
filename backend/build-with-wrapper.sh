#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

# Retry only Maven initialization, where the Wrapper downloads its pinned distribution.
for attempt in 1 2 3; do
    if timeout 120s ./mvnw -B -ntp --version; then
        exec ./mvnw -B -ntp "$@"
    fi
    if (( attempt < 3 )); then
        printf 'Maven initialization failed (attempt %s of 3). Retrying.\n' "$attempt" >&2
        sleep "$(( attempt * 2 ))"
    fi
done
printf 'Maven initialization failed after three attempts.\n' >&2
exit 1
