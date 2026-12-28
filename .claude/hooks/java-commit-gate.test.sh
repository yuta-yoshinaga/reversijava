#!/usr/bin/env bash
set -euo pipefail
hook_dir=$(cd "$(dirname "$0")" && pwd)
gate=$hook_dir/java-commit-gate.sh
root=$(mktemp -d)
trap 'rm -rf "$root"' EXIT
repo=$root/repo
fakebin=$root/fakebin
mkdir -p "$repo" "$fakebin"
git -C "$repo" init -q
git -C "$repo" config user.name Test
git -C "$repo" config user.email test@example.invalid
cat >"$fakebin/docker" <<'SH'
#!/usr/bin/env bash
exit 0
SH
chmod +x "$fakebin/docker"

marker=$root/marker
run_gate() {
  local command_text=$1 path=$2
  printf '{"tool_input":{"command":"%s"}}' "$command_text" |
    (cd "$repo" && PATH="$path" GATE_MARKER="$marker" bash "$gate")
}
clear_marker() { rm -f "$marker"; }
expect_count() {
  local expected=$1 text=${2:-} count=0
  if [[ -f $marker ]]; then
    count=$(wc -l <"$marker")
    if [[ -n $text ]] && ! grep -Fxq -- "$text" "$marker"; then
      printf 'expected marker text %s, got %s\n' "$text" "$(cat "$marker")"; exit 1
    fi
  fi
  [[ $count -eq $expected ]] || { printf 'expected %s test runs, got %s\n' "$expected" "$count"; exit 1; }
}
expect_allow() {
  local result
  result=$(run_gate "$1" "$fakebin:$PATH")
  [[ $result == '{}' ]] || { printf 'expected allow, got %s\n' "$result"; exit 1; }
  expect_count "$2" "${3:-}"
}
expect_deny() {
  local command_text=$1 path=$2 expected=$3 result
  result=$(run_gate "$command_text" "$path")
  [[ $result == *'"permissionDecision":"deny"'* && $result == *"$expected"* ]] || {
    printf 'expected deny containing %s, got %s\n' "$expected" "$result"; exit 1;
  }
}
stage_file() {
  mkdir -p "$repo/$(dirname "$1")"
  printf '%s\n' "$2" >"$repo/$1"
  git -C "$repo" add -- "$1"
}
clear_index() { git -C "$repo" rm -rf --cached -q . 2>/dev/null || true; }

stage_file scripts/test.sh 'printf "%s\\n" staged-ok >> "$GATE_MARKER"'
stage_file src/Main.java 'class Main {}'
clear_marker; expect_allow 'git commit' 1 staged-ok
printf '%s\n' '  ok staged Java test passes'

stage_file scripts/test.sh 'printf "%s\\n" staged-fail >> "$GATE_MARKER"; echo staged failure; exit 1'
clear_marker; expect_deny 'git commit' "$fakebin:$PATH" 'staged failure'; expect_count 1 staged-fail
printf '%s\n' '  ok staged test failure denies'

clear_index
stage_file README.md 'docs'
clear_marker; expect_allow 'git commit' 0
printf '%s\n' '  ok non-Java commit skips tests'

clear_index
stage_file scripts/test.sh 'printf "%s\\n" pom-only >> "$GATE_MARKER"'
stage_file pom.xml '<project/>'
clear_marker; expect_allow 'git commit' 1 pom-only
printf '%s\n' '  ok pom.xml alone triggers tests'

clear_index
stage_file scripts/test.sh 'printf "%s\\n" index-ok >> "$GATE_MARKER"'
stage_file src/Main.java 'class Main {}'
printf '%s\n' 'broken working tree' >"$repo/scripts/test.sh"
clear_marker; expect_allow 'git commit' 1 index-ok
printf '%s\n' '  ok working tree is ignored'

stage_file scripts/test.sh 'printf "%s\\n" index-fail >> "$GATE_MARKER"; echo staged index is broken; exit 1'
printf '%s\n' 'echo healthy worktree' >"$repo/scripts/test.sh"
clear_marker; expect_deny 'git commit' "$fakebin:$PATH" 'staged index is broken'; expect_count 1 index-fail
printf '%s\n' '  ok broken index denies despite healthy working tree'

clear_index
stage_file src/Main.java 'class Main {}'
clear_marker; expect_deny 'git commit' "$fakebin:$PATH" 'scripts/test.sh'; expect_count 0
printf '%s\n' '  ok missing staged test script denies'

clear_index
stage_file scripts/test.sh 'printf "%s\\n" staged-ok >> "$GATE_MARKER"'
stage_file src/Main.java 'class Main {}'
path_no_docker=$root/no-docker
mkdir -p "$path_no_docker"
for tool in bash git jq grep mktemp tail dirname cat; do
  target=$(command -v "$tool")
  ln -s "$target" "$path_no_docker/$tool"
done
clear_marker; expect_deny 'git commit' "$path_no_docker" 'docker is required'; expect_count 0
printf '%s\n' '  ok missing docker denies'

# Both successful and failed runs must remove their temporary files.
for outcome in success failure; do
  tmp_check=$root/tmp-$outcome
  mkdir -p "$tmp_check"
  clear_index
  if [[ $outcome == success ]]; then
    stage_file scripts/test.sh 'exit 0'
  else
    stage_file scripts/test.sh 'exit 1'
  fi
  stage_file src/Tmp.java 'class Tmp {}'
  printf '{"tool_input":{"command":"git commit"}}' |
    (cd "$repo" && PATH="$fakebin:$PATH" TMPDIR="$tmp_check" GATE_MARKER="$marker" bash "$gate") >/dev/null
  [[ -z $(find "$tmp_check" -mindepth 1 -print -quit) ]] || { printf 'TMPDIR not empty after %s run\n' "$outcome"; exit 1; }
done

git -C "$repo" add scripts/test.sh src/Main.java
tree=$(git -C "$repo" write-tree)
commit=$(printf '%s\n' 'test base' | git -C "$repo" commit-tree "$tree")
git -C "$repo" branch gate-base "$commit"
worktree=$root/worktree
git -C "$repo" worktree add -q -b gate-worktree "$worktree" gate-base
printf '%s\n' 'printf "%s\\n" worktree >> "$GATE_MARKER"' >"$worktree/scripts/test.sh"
printf '%s\n' 'class Linked {}' >"$worktree/src/Linked.java"
git -C "$worktree" add scripts/test.sh src/Linked.java
clear_marker
result=$(printf '{"tool_input":{"command":"git -C %s commit"}}' "$worktree" |
  (cd "$repo" && PATH="$fakebin:$PATH" GATE_MARKER="$marker" bash "$gate"))
[[ $result == '{}' ]] || { printf 'expected linked worktree allow, got %s\n' "$result"; exit 1; }; expect_count 1 worktree
printf '%s\n' '  ok git -C worktree commit target is checked'
clear_marker; expect_allow 'git status' 0
printf '%s\n' '  ok non-commit command skips gate'
