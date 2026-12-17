#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../.."
fixture=$(mktemp -d)
trap 'rm -f -- "$fixture/mvnw" "$fixture/build-with-wrapper.sh" "$fixture/calls" "$fixture/sleep"; rmdir -- "$fixture"' EXIT
cp backend/build-with-wrapper.sh "$fixture/"
cat > "$fixture/mvnw" <<'WRAPPER'
#!/usr/bin/env bash
printf '%s\n' "$*" >> calls
if [[ "${*: -1}" == --version ]]; then
    (( $(wc -l < calls) > VERSION_FAILURES ))
else
    exit 17
fi
WRAPPER
cat > "$fixture/sleep" <<'WAIT'
#!/usr/bin/env bash
exit 0
WAIT
chmod +x "$fixture/mvnw" "$fixture/sleep"
export PATH="$fixture:$PATH"
cd "$fixture"

code=0
VERSION_FAILURES=2 ./build-with-wrapper.sh verify >/dev/null 2>&1 || code=$?
test "$code" -eq 17
test "$(grep -c -- '--version$' calls)" -eq 3
test "$(grep -c -- 'verify$' calls)" -eq 1

: > calls
code=0
VERSION_FAILURES=3 ./build-with-wrapper.sh verify >/dev/null 2>&1 || code=$?
test "$code" -eq 1
test "$(wc -l < calls)" -eq 3
! grep -q -- 'verify$' calls
printf 'Maven initialization retries are bounded and the build runs once after initialization.\n'
