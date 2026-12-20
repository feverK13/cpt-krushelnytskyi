#!/usr/bin/env bash
# Smoke test of the built wheel in a clean virtual environment.
# Run from lab07/ after `python -m build`.
set -u

fail() {
    echo "SMOKE FAILED: $1" >&2
    exit 1
}

# The script removes directories by relative path, so the working directory matters.
[ -f pyproject.toml ] && [ -d scripts ] || fail "run from lab07/"

shopt -s nullglob
wheels=(dist/kzp_lab07-*.whl)
[ "${#wheels[@]}" -eq 1 ] || fail "expected exactly one wheel in dist/, found ${#wheels[@]}"
wheel=${wheels[0]}

venv=.venv-wheel
out=reports/ci
golden=tests/data/legacy-report.txt
fixtures=(data/input.csv data/invalid.csv data/all-out-of-stock.csv)

# The wheel must be imported from the clean environment, not from the sources.
unset PYTHONPATH

rm -rf "$venv" || fail "cannot remove $venv"
python -m venv "$venv" || fail "cannot create $venv"
if [ -d "$venv/Scripts" ]; then
    bin=$venv/Scripts
else
    bin=$venv/bin
fi
"$bin/python" -m pip install --no-deps "$wheel" || fail "cannot install $wheel"
"$bin/python" -m pip list || fail "pip list"
app=$bin/kzp-lab07

rm -rf "$out" || fail "cannot remove $out"
mkdir -p "$out" || fail "cannot create $out"

# macOS has shasum but may lack sha256sum.
hash_files() {
    if command -v sha256sum >/dev/null 2>&1; then
        sha256sum "$@"
    else
        shasum -a 256 "$@"
    fi
}

failures=0

check_failed() {
    echo "CHECK FAILED: $1" >&2
    failures=$((failures + 1))
}

# run <name> <expected exit code> <arguments of kzp-lab07>
run() {
    local name=$1 expected=$2
    shift 2
    "$app" "$@" >"$out/$name.out" 2>"$out/$name.err"
    local actual=$?
    echo "$name: expected $expected, actual $actual" | tee -a "$out/exit-codes.txt"
    if [ "$actual" -ne "$expected" ]; then
        check_failed "exit code of scenario $name"
        cat "$out/$name.err" >&2
    fi
}

before=$(hash_files "${fixtures[@]}") || fail "cannot hash the input files"

run ok 0 data/input.csv "$out/report.txt"
run support 0 --support data/input.csv "$out/report-support.txt"
run empty-selection 0 data/all-out-of-stock.csv "$out/report-empty.txt"
run invalid 2 data/invalid.csv "$out/report-invalid.txt"
run missing 2 data/does-not-exist.csv "$out/report-missing.txt"
run same-file 2 data/input.csv data/input.csv
run version 0 --version

after=$(hash_files "${fixtures[@]}") || fail "cannot hash the input files"

cmp "$golden" "$out/report.txt" || check_failed "report.txt differs from $golden"
# The arithmetic expansion drops the padding that BSD wc puts before the number.
head -c "$(($(wc -c <"$golden")))" "$out/report-support.txt" | cmp -s - "$golden" ||
    check_failed "report-support.txt does not start with $golden"
for line in "Загальна вартість складу: 162804.00" "Загальна вартість підтримки: 2124.02"; do
    grep -qF "$line" "$out/report-support.txt" || check_failed "report-support.txt has no line: $line"
done
[ ! -e "$out/report-invalid.txt" ] || check_failed "invalid input created an output file"
grep -qF "Рядок 3: поле price має бути числом" "$out/invalid.err" ||
    check_failed "invalid.err has no message about line 3"
[ "$before" = "$after" ] || check_failed "an input file changed"

[ "$failures" -eq 0 ] || fail "$failures check(s) failed"
echo "SMOKE OK"
exit 0
