#!/usr/bin/env bash
# Check staged Java projects in an isolated index snapshot.
set -uo pipefail
launch_dir=$PWD
hook_dir=${BASH_SOURCE[0]%/*}
hook_dir=$(cd "$hook_dir" && pwd)
source "$hook_dir/lib/commit_target.sh"
cd "$(git rev-parse --show-toplevel)" || exit 1
session_root=$PWD

payload=$(cat)
cmd=$(printf '%s' "$payload" | jq -r '.tool_input.command // ""')
resolve_commit_target "$cmd" "$launch_dir" "$session_root"
target_status=$?
if [ "$target_status" -eq 2 ]; then
  jq -nc --arg reason "$COMMIT_TARGET_ERROR" '{hookSpecificOutput:{hookEventName:"PreToolUse",permissionDecision:"deny",permissionDecisionReason:$reason}}'
  exit 0
fi
if [ "$target_status" -ne 0 ]; then echo '{}'; exit 0; fi
cd "$COMMIT_TARGET" || { echo '{}'; exit 0; }

if ! git diff --cached --name-only | grep -qE '(^|/)([^/]+\.java|pom\.xml)$'; then
  echo '{}'
  exit 0
fi

deny() {
  jq -nc --arg reason "$1" '{hookSpecificOutput:{hookEventName:"PreToolUse",permissionDecision:"deny",permissionDecisionReason:$reason}}'
}

if ! command -v docker >/dev/null 2>&1; then
  deny 'Blocked: docker is required to run the staged Java tests.'
  exit 0
fi
if ! git cat-file -e :scripts/test.sh 2>/dev/null; then
  deny 'Blocked: the staged index must include scripts/test.sh so its tests can run.'
  exit 0
fi

tmp_dir=$(mktemp -d) || {
  deny 'Blocked: could not create a temporary staged workspace.'
  exit 0
}
trap 'rm -rf "$tmp_dir"' EXIT
if ! git checkout-index -a --prefix="$tmp_dir/"; then
  deny 'Blocked: could not write the staged index to a temporary workspace.'
  exit 0
fi

test_out=$(mktemp) || {
  deny 'Blocked: could not capture staged test output.'
  exit 0
}
trap 'rm -rf "$tmp_dir"; rm -f "$test_out"' EXIT
(cd "$tmp_dir" && bash scripts/test.sh) >"$test_out" 2>&1
test_rc=$?
if [ "$test_rc" -ne 0 ]; then
  tail_text=$(tail -n 30 "$test_out")
  deny "Staged scripts/test.sh failed (exit ${test_rc}):"$'\n'"${tail_text}"
else
  echo '{}'
fi
