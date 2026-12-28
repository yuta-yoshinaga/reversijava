#!/usr/bin/env bash
# Check Java commits using the staged index.
set -uo pipefail
for tool in jq python3; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    printf 'java-commit-gate: %s is required\n' "$tool" >&2
    exit 2
  fi
done
hook_dir=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
repo_root=$(cd "$hook_dir/../.." && pwd)
common_dir=$(git -C "$repo_root" -c core.fsmonitor=false rev-parse --path-format=absolute --git-common-dir 2>/dev/null) || exit 2
payload=$(cat)
cmd=$(printf '%s' "$payload" | jq -r '.tool_input.command // ""')
parsed=$(python3 -I -B - "$cmd" "$hook_dir/lib/shell_segments.py" "$repo_root" "$common_dir" <<'PY'
import importlib.util, os, subprocess, sys
command, parser_path, root, own_common = sys.argv[1:]
own_common = os.path.realpath(own_common)
spec = importlib.util.spec_from_file_location('shell_segments', parser_path)
module = importlib.util.module_from_spec(spec)
try:
    spec.loader.exec_module(module)
    tokens = module.tokens(command)
except Exception:
    print('parse-error' if 'git' in command and 'commit' in command else 'none')
    raise SystemExit

def common(directory, opts):
    try:
        p = subprocess.run(['git', *opts, '-c', 'core.fsmonitor=false', 'rev-parse', '--path-format=absolute', '--git-common-dir'], cwd=directory, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True)
        return os.path.realpath(p.stdout.strip()) if p.returncode == 0 else None
    except OSError: return None

def split_segments(ts):
    out=[]; cur=[]; depth=0
    for t in ts:
        if t and all(c in ';&|()\n' for c in t):
            for c in t:
                if c == '(':
                    if cur: out.append((cur, depth)); cur=[]
                    depth += 1
                elif c == ')':
                    if cur: out.append((cur, depth)); cur=[]
                    depth=max(0, depth-1)
                elif cur:
                    out.append((cur, depth)); cur=[]
        else: cur.append(t)
    if cur: out.append((cur, depth))
    return out

start=os.getcwd(); cwd=start; segments=split_segments(tokens); commits=[]; uncertain=False
wrappers={'command','exec','env','sudo','nohup','time'}
global_values={'-C','-c','--git-dir','--work-tree','--namespace','--exec-path'}
controls={'if','then','else','elif','fi','do','done','while','until','!','{','}'}
depth=0; saved_cwds={}
for words, segment_depth in segments:
    if segment_depth > depth:
        saved_cwds[segment_depth]=cwd
    elif segment_depth < depth:
        cwd=saved_cwds.get(segment_depth, start)
        for key in [key for key in saved_cwds if key > segment_depth]: saved_cwds.pop(key, None)
    depth=segment_depth
    i=0
    while i < len(words) and words[i] in controls: i+=1
    while i < len(words) and (words[i] in wrappers or (('=' in words[i]) and not words[i].startswith('-'))): i+=1
    if i<len(words) and words[i]=='cd':
        if i+1<len(words):
            dest=words[i+1]
            if dest == '-' or '$' in dest or '`' in dest or dest.startswith('~') and dest != '~':
                if dest.startswith('~') and '$' not in dest and '`' not in dest:
                    dest=os.path.expanduser(dest)
                else:
                    cwd=None; uncertain=True
            elif dest == '~': dest=os.path.expanduser(dest)
            if cwd is not None and dest != '-':
                candidate=os.path.abspath(os.path.join(cwd,dest))
                if os.path.isdir(candidate): cwd=candidate
                else: cwd=None; uncertain=True
        continue
    if i>=len(words) or words[i]!='git':
        continue
    git_start=i; i+=1; opts=[]; non_single=False
    while i<len(words) and words[i].startswith('-'):
        a=words[i]
        if a in global_values:
            if i+1>=len(words): break
            if a in ('-C','--git-dir','--work-tree'): opts += [a,words[i+1]]
            else: non_single=True
            i+=2
        else:
            non_single=True
            i+=1
    if i>=len(words) or words[i]!='commit': continue
    target=common(cwd or start,opts)
    if target is not None and target != own_common: continue
    # A permitted invocation is only git commit, optionally prefixed by git -C;
    # allow a simple stdout pipe and redirections after it.
    before=words[:git_start]
    prefix_ok=(not before)
    args=words[i+1:]
    pipe_words=segments[1][0] if len(segments)==2 else []
    pipe_tail=(len(segments)==2 and pipe_words[:1]==['tail'] and (pipe_words[:2]==['tail','-3'] or pipe_words[:1]==['tail']))
    if '|' in args:
        pipe=args.index('|'); tail=args[pipe+1:]; args=args[:pipe]
        pipe_tail=(tail[:2]==['tail','-3'] or tail[:1]==['tail'])
    # Delimiters are split already; shell redirections were removed by lexer.
    single=prefix_ok and pipe_tail or prefix_ok and '|' not in words
    if non_single or any(opts[j] != '-C' for j in range(0, len(opts), 2)): single=False
    if len(segments)!=1 and not (len(segments)==2 and pipe_tail): single=False
    if before and before[0] not in wrappers: single=False
    commits.append((single,cwd,opts,target))
if not commits: print('none')
elif len(commits)==1 and commits[0][0] and commits[0][1] is not None and not uncertain:
    target=commits[0][1]
    opts=commits[0][2]
    j=0
    while j<len(opts):
        if opts[j]=='-C' and j+1<len(opts): target=os.path.abspath(os.path.join(target,opts[j+1])); j+=2
        else: j+=1
    print('single\t'+target)
else:
    print('compound')
    candidates=[]
    for _, directory, opts, target_common in commits:
        if directory is None or target_common is None:
            candidates.extend([root, start])
        elif target_common == own_common:
            target=directory
            j=0
            while j<len(opts):
                if opts[j]=='-C' and j+1<len(opts): target=os.path.abspath(os.path.join(target,opts[j+1])); j+=2
                else: j+=1
            candidates.append(target)
    for target in dict.fromkeys(candidates): print(target)
PY
)
if [[ $parsed == parse-error || -z $parsed ]]; then
  jq -nc '{hookSpecificOutput:{hookEventName:"PreToolUse",permissionDecision:"deny",permissionDecisionReason:"Blocked: could not safely parse a command containing git and commit."}}'
  exit 0
fi
first_line=${parsed%%$'\n'*}
mode=${first_line%%$'\t'*}
if [[ $mode != none && $mode != compound && $mode != single ]]; then
  jq -nc '{hookSpecificOutput:{hookEventName:"PreToolUse",permissionDecision:"deny",permissionDecisionReason:"Blocked: could not safely parse a command containing git and commit."}}'
  exit 0
fi
[[ $parsed == none ]] && { echo '{}'; exit 0; }
if [[ $mode == compound ]]; then
  changed=''
  while IFS= read -r target; do
    [[ -n $target ]] || continue
    if git -C "$target" rev-parse --show-toplevel >/dev/null 2>&1; then
      changed+=$(git -C "$target" -c core.fsmonitor=false diff --name-only; git -C "$target" -c core.fsmonitor=false diff --cached --name-only; git -C "$target" -c core.fsmonitor=false ls-files --others --exclude-standard)
      changed+=$'\n'
    fi
  done < <(printf '%s\n' "$parsed" | tail -n +2)
  if printf '%s\n' "$changed" | grep -qE '(^|/)([^/]+\.java|pom\.xml)$'; then
    jq -nc '{hookSpecificOutput:{hookEventName:"PreToolUse",permissionDecision:"deny",permissionDecisionReason:"Blocked: Java changes require staging first. Run git add first, then run git commit by itself."}}'
  else echo '{}'; fi
  exit 0
fi
IFS=$'\t' read -r _ target <<<"$parsed"
if ! git -C "$target" -c core.fsmonitor=false diff --cached --name-only | grep -qE '(^|/)([^/]+\.java|pom\.xml)$'; then echo '{}'; exit 0; fi

deny() { jq -nc --arg reason "$1" '{hookSpecificOutput:{hookEventName:"PreToolUse",permissionDecision:"deny",permissionDecisionReason:$reason}}'; }
if ! command -v docker >/dev/null 2>&1; then deny 'Blocked: docker is required to run the staged Java tests.'; exit 0; fi
if ! git -C "$target" -c core.fsmonitor=false cat-file -e :scripts/test.sh 2>/dev/null; then deny 'Blocked: the staged index must include scripts/test.sh so its tests can run.'; exit 0; fi
tmp_dir=$(mktemp -d) || { deny 'Blocked: could not create a temporary staged workspace.'; exit 0; }
test_out=$(mktemp) || { rm -rf "$tmp_dir"; deny 'Blocked: could not capture staged test output.'; exit 0; }
trap 'rm -rf "$tmp_dir"; rm -f "$test_out"' EXIT
if ! git -C "$target" checkout-index -a --prefix="$tmp_dir/"; then deny 'Blocked: could not write the staged index to a temporary workspace.'; exit 0; fi
(cd "$tmp_dir" && timeout --kill-after=10 "${JAVA_GATE_TIMEOUT:-240}" bash scripts/test.sh) >"$test_out" 2>&1
test_rc=$?
if [[ $test_rc -eq 124 || $test_rc -eq 137 ]]; then deny 'Blocked: staged Java tests timed out. Run scripts/test.sh once first to download dependencies.'
elif [[ $test_rc -ne 0 ]]; then tail_text=$(tail -n 30 "$test_out"); deny "Staged scripts/test.sh failed (exit ${test_rc}):"$'\n'"${tail_text}"
else echo '{}'; fi
