#!/usr/bin/env bash
set -uo pipefail
root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
tmp=$(mktemp -d)
pids=()
stop_tree() {
  local pid=$1 child
  while read -r child; do
    [[ -n $child ]] && stop_tree "$child"
  done < <(pgrep -P "$pid" 2>/dev/null || true)
  kill -TERM "$pid" 2>/dev/null || true
}
cleanup() {
  local pid
  for pid in "${pids[@]}"; do [[ -n $pid ]] && stop_tree "$pid"; done
  for pid in "${pids[@]}"; do [[ -n $pid ]] && wait "$pid" 2>/dev/null || true; done
  rm -rf "$tmp"
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
run() { local id=$1; shift; (cd "$root" && "$@") >"$tmp/$id.log" 2>&1; echo $? >"$tmp/$id.rc"; }
run jdk21 env REVERSI_JDK=21 scripts/mvn.sh clean verify & p1=$!; pids+=("$p1")
run jdk8 env REVERSI_JDK=8 scripts/mvn.sh clean verify & p2=$!; pids+=("$p2")
run hooks scripts/hooks-test.sh & p3=$!; pids+=("$p3")
wait "$p1"; wait "$p2"; wait "$p3"
failed=0
for id in jdk21 jdk8 hooks; do rc=$(cat "$tmp/$id.rc"); if [[ $rc == 0 ]]; then echo "PASS $id"; else echo "FAIL $id (exit $rc)"; tail -n 40 "$tmp/$id.log"; failed=1; fi; done
exit "$failed"
