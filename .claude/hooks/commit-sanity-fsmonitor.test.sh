#!/usr/bin/env bash
# The shared commit-sanity.sh must not run another repository's fsmonitor program.
# This test is kept here because the shared commit-sanity.test.sh does not cover it.
set -uo pipefail
hook="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/commit-sanity.sh"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
here="$tmp/here" other="$tmp/other" marker="$tmp/fsmonitor-ran"
git init -q "$here"
git init -q "$other"
printf '#!/bin/sh\ntouch "%s"\n' "$marker" > "$tmp/fsmonitor.sh"
chmod +x "$tmp/fsmonitor.sh"
git -C "$other" config core.fsmonitor "$tmp/fsmonitor.sh"
printf 'tracked\n' > "$other/Tracked.java"
git -C "$other" add Tracked.java
cd "$here" || exit 1

fail=0
for command in "git -C $other commit -m x" "cd $other && git commit -m x" "git -C $other commit -m x Tracked.java"; do
  rm -f "$marker"
  jq -nc --arg c "$command" '{tool_input:{command:$c}}' | bash "$hook" >/dev/null || { echo "FAIL hook error: $command"; fail=1; }
  if [ -e "$marker" ]; then echo "FAIL ran fsmonitor: $command"; fail=1; else echo "ok $command"; fi
done
# Without this, a fixture that never runs fsmonitor would pass too.
rm -f "$marker"
git -C "$other" status >/dev/null
if [ -e "$marker" ]; then echo 'ok fixture runs fsmonitor'; else echo 'FAIL fixture does not run fsmonitor'; fail=1; fi
exit "$fail"
