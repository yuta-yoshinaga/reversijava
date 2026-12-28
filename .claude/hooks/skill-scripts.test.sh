#!/usr/bin/env bash
set -euo pipefail
ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
PASS=0; FAIL=0
check() { local label=$1 expected=$2; shift 2; local rc=0; "$@" >"$TMP/out" 2>&1 || rc=$?; if [[ $rc == "$expected" ]]; then echo "ok - $label"; PASS=$((PASS+1)); else echo "FAIL - $label expected $expected got $rc"; cat "$TMP/out"; FAIL=$((FAIL+1)); fi; }
verdict() { if grep -Fxq "$1" "$TMP/out"; then echo "ok - $1"; PASS=$((PASS+1)); else echo "FAIL - expected $1"; cat "$TMP/out"; FAIL=$((FAIL+1)); fi; }
mutate=$ROOT/.claude/skills/mutation-proof/scripts/mutate.sh
printf 'OLD\r\nKEEP\r\n' > "$TMP/crlf.java"
cat > "$TMP/case.sh" <<'CASE'
#!/usr/bin/env bash
python3 - "$1" "$2" <<'PY'
from pathlib import Path
import sys
changed=Path(sys.argv[1]).read_bytes().startswith(b'NEW'); mode=sys.argv[2]
if mode == 'proven': print('[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0'); raise SystemExit(1 if changed else 0)
if mode == 'passing': print('[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0'); raise SystemExit(0)
if mode == 'compile': print('Compilation error' if changed else '[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0'); raise SystemExit(1 if changed else 0)
if mode == 'zero': print('[ERROR] Tests run: 0, Failures: 0, Errors: 0, Skipped: 0' if changed else '[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0'); raise SystemExit(1 if changed else 0)
if mode == 'broken': print('[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0'); raise SystemExit(1)
PY
CASE
chmod +x "$TMP/case.sh"
check 'mutation proven' 0 bash "$mutate" "$TMP/crlf.java" OLD NEW -- "$TMP/case.sh" "$TMP/crlf.java" proven; verdict PROVEN
check 'mutation pass' 1 bash "$mutate" "$TMP/crlf.java" OLD NEW -- "$TMP/case.sh" "$TMP/crlf.java" passing; verdict 'NOT PROVEN'
check 'mutation compile error' 1 bash "$mutate" "$TMP/crlf.java" OLD NEW -- "$TMP/case.sh" "$TMP/crlf.java" compile; verdict INCONCLUSIVE
check 'mutation zero tests' 1 bash "$mutate" "$TMP/crlf.java" OLD NEW -- "$TMP/case.sh" "$TMP/crlf.java" zero; verdict INCONCLUSIVE
check 'mutation broken baseline' 1 bash "$mutate" "$TMP/crlf.java" OLD NEW -- "$TMP/case.sh" "$TMP/crlf.java" broken; verdict 'BROKEN BASELINE'
python3 - "$TMP/crlf.java" <<'PY'
from pathlib import Path
import sys
assert Path(sys.argv[1]).read_bytes()==b'OLD\r\nKEEP\r\n'
PY
echo 'ok - CRLF bytes restored'; PASS=$((PASS+1))
printf 'OLD OLD\r\n' > "$TMP/duplicate.java"
check 'duplicate literal abort' 3 bash "$mutate" "$TMP/duplicate.java" OLD NEW -- true

repo="$TMP/repo"; mkdir -p "$repo/.claude/skills/coverage-gate/scripts" "$repo/scripts" "$repo/src/jp/gr/java_conf/yuta_yoshinaga/reversi/model" "$TMP/bin"
cp "$ROOT/.claude/skills/coverage-gate/scripts/coverage-gate.sh" "$repo/.claude/skills/coverage-gate/scripts/"
printf 'class ReversiPoint {}\n' > "$repo/src/jp/gr/java_conf/yuta_yoshinaga/reversi/model/ReversiPoint.java"
printf 'interface ReversiPlayInterface {}\n' > "$repo/src/jp/gr/java_conf/yuta_yoshinaga/reversi/model/ReversiPlayInterface.java"
printf '#!/usr/bin/env bash\n[[ ${TEST_FAIL:-0} == 0 ]] || exit 1\n' > "$repo/scripts/test.sh"; chmod +x "$repo/scripts/test.sh"
cat > "$TMP/bin/git" <<'GIT'
#!/usr/bin/env bash
case "$1" in rev-parse) [[ ${4:-} != 'nowhere^{commit}' ]] ;; diff) case "$*" in *'HEAD...HEAD'*) :;; *) printf '%s\n' 'src/jp/gr/java_conf/yuta_yoshinaga/reversi/model/ReversiPoint.java' 'src/jp/gr/java_conf/yuta_yoshinaga/reversi/model/ReversiPlayInterface.java';; esac ;; ls-files) :;; esac
GIT
chmod +x "$TMP/bin/git"
cat > "$TMP/good.csv" <<'CSV'
GROUP,PACKAGE,CLASS,INSTRUCTION_MISSED,INSTRUCTION_COVERED,BRANCH_MISSED,BRANCH_COVERED,LINE_MISSED,LINE_COVERED,COMPLEXITY_MISSED,COMPLEXITY_COVERED,METHOD_MISSED,METHOD_COVERED
x,jp/gr/java_conf/yuta_yoshinaga/reversi/model,ReversiPoint,0,1,0,0,2,8,0,1,0,1
CSV
cov="$repo/.claude/skills/coverage-gate/scripts/coverage-gate.sh"
check 'coverage pass' 0 env PATH="$TMP/bin:$PATH" COVERAGE_CSV="$TMP/good.csv" bash "$cov" HEAD
sed 's/,2,8,/,3,7,/' "$TMP/good.csv" > "$TMP/low.csv"
check 'coverage below 80' 1 env PATH="$TMP/bin:$PATH" COVERAGE_CSV="$TMP/low.csv" bash "$cov" HEAD
check 'coverage at 80' 0 env PATH="$TMP/bin:$PATH" COVERAGE_CSV="$TMP/good.csv" bash "$cov" HEAD
cat > "$TMP/interface.csv" <<'CSV'
GROUP,PACKAGE,CLASS,INSTRUCTION_MISSED,INSTRUCTION_COVERED,BRANCH_MISSED,BRANCH_COVERED,LINE_MISSED,LINE_COVERED,COMPLEXITY_MISSED,COMPLEXITY_COVERED,METHOD_MISSED,METHOD_COVERED
x,jp/gr/java_conf/yuta_yoshinaga/reversi/model,ReversiPoint,0,1,0,0,0,10,0,1,0,1
CSV
check 'coverage interface no statements' 0 env PATH="$TMP/bin:$PATH" COVERAGE_CSV="$TMP/interface.csv" bash "$cov" HEAD
sed 's/,ReversiPoint,/,OtherClass,/' "$TMP/interface.csv" > "$TMP/missing.csv"
check 'coverage missing class' 1 env PATH="$TMP/bin:$PATH" COVERAGE_CSV="$TMP/missing.csv" bash "$cov" HEAD
cat > "$TMP/bin/git" <<'GIT'
#!/usr/bin/env bash
case "$1" in rev-parse) [[ ${4:-} != 'nowhere^{commit}' ]] ;; diff|ls-files) : ;; esac
GIT
chmod +x "$TMP/bin/git"
check 'coverage no target changes' 0 env PATH="$TMP/bin:$PATH" COVERAGE_CSV="$TMP/good.csv" bash "$cov" HEAD
check 'coverage missing base' 2 env PATH="$TMP/bin:$PATH" COVERAGE_CSV="$TMP/good.csv" bash "$cov" nowhere
# Without COVERAGE_CSV, the test command runs once and its failure blocks the gate.
cat > "$TMP/bin/git" <<'GIT'
#!/usr/bin/env bash
case "$1" in rev-parse) [[ ${4:-} != 'nowhere^{commit}' ]] ;; diff) case "$*" in *'HEAD...HEAD'*) :;; *) printf '%s\n' 'src/jp/gr/java_conf/yuta_yoshinaga/reversi/model/ReversiPoint.java';; esac ;; ls-files) :;; esac
GIT
chmod +x "$TMP/bin/git"
mkdir -p "$repo/target/site/jacoco"; cp "$TMP/good.csv" "$repo/target/site/jacoco/jacoco.csv"
echo 0 > "$TMP/count"
cat > "$repo/scripts/test.sh" <<'TEST'
#!/usr/bin/env bash
n=$(cat "$COUNT_FILE"); echo $((n+1)) > "$COUNT_FILE"
[[ ${TEST_FAIL:-0} == 0 ]] || exit 1
TEST
chmod +x "$repo/scripts/test.sh"
check 'coverage runs tests once' 0 env COUNT_FILE="$TMP/count" PATH="$TMP/bin:$PATH" bash "$cov" HEAD
[[ $(cat "$TMP/count") == 1 ]] && { echo 'ok - coverage ran one test command'; PASS=$((PASS+1)); } || { echo 'FAIL - coverage test count'; FAIL=$((FAIL+1)); }
echo 0 > "$TMP/count"
check 'coverage test failure blocks' 1 env COUNT_FILE="$TMP/count" TEST_FAIL=1 PATH="$TMP/bin:$PATH" bash "$cov" HEAD
[[ $(cat "$TMP/count") == 1 ]] && { echo 'ok - failing test command ran once'; PASS=$((PASS+1)); } || { echo 'FAIL - failing test count'; FAIL=$((FAIL+1)); }
cat > "$TMP/bin/gh" <<'GH'
#!/usr/bin/env bash
if [[ $1 == pr && $2 == view ]]; then if [[ $* == *headRefOid* ]]; then echo abc123; else echo 0; fi
elif [[ $1 == pr && $2 == checks ]]; then echo '[{"bucket":"pass","name":"Hook Tests"},{"bucket":"pass","name":"Java Tests (JDK 8)"},{"bucket":"pass","name":"Java Tests (JDK 21)"}]'
elif [[ $1 == api ]]; then :; fi
GH
chmod +x "$TMP/bin/gh"
check 'merge gate required Java checks' 0 env PATH="$TMP/bin:$PATH" bash "$ROOT/.claude/skills/land-pr/scripts/merge-gate.sh" 1 abc123
[[ $FAIL == 0 ]] || exit 1
echo "$PASS passed, $FAIL failed"
