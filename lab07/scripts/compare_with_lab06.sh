#!/usr/bin/env bash
# Compares the reports of the built lab07 wheel with the reports of the Lab 6 package.
# Run from lab07/ after `python -m build`.
set -u

fail() {
    echo "COMPARE FAILED: $1" >&2
    exit 1
}

# The script removes directories by relative path, so the working directory matters.
[ -f pyproject.toml ] && [ -d scripts ] || fail "run from lab07/"
[ -f ../lab06/pyproject.toml ] || fail "../lab06 is missing"

shopt -s nullglob
wheels=(dist/kzp_lab07-*.whl)
[ "${#wheels[@]}" -eq 1 ] || fail "expected exactly one wheel in dist/, found ${#wheels[@]}"
wheel=${wheels[0]}

venv_old=.venv-old
venv_new=.venv-new
out=reports/compare
fixtures=(data/input.csv data/invalid.csv data/all-out-of-stock.csv)

# Both packages must be imported from their clean environments, not from the sources.
unset PYTHONPATH

# make_venv <directory> <package to install>
make_venv() {
    local venv=$1 package=$2
    rm -rf "$venv" || fail "cannot remove $venv"
    python -m venv "$venv" || fail "cannot create $venv"
    if [ -d "$venv/Scripts" ]; then
        bin=$venv/Scripts
    else
        bin=$venv/bin
    fi
    "$bin/python" -m pip install --no-deps "$package" || fail "cannot install $package"
}

make_venv "$venv_old" ../lab06
bin_old=$bin
make_venv "$venv_new" "$wheel"
bin_new=$bin

rm -rf "$out" || fail "cannot remove $out"
mkdir -p "$out/old" "$out/new" || fail "cannot create $out"

for side_bin in "$bin_old" "$bin_new"; do
    echo "== $side_bin" >>"$out/versions.txt"
    "$side_bin/python" -m pip list >>"$out/versions.txt" || fail "pip list"
done
cat "$out/versions.txt"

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

# 5000 rows with the categories of data/input.csv; every seventh row is out of stock.
generated=$out/generated.csv
PYTHONUTF8=1 "$bin_old/python" - "$generated" <<'PY' || fail "cannot generate $generated"
import csv
import sys

TEMPLATES = [
    ("Ноутбук A", "Ноутбуки", 30000.0, 24, 1),
    ("Ноутбук B", "Ноутбуки", 20000.0, 24, 0),
    ("Монітор X", "Монітори", 8000.0, 36, 1),
    ("Миша M, бездротова", "Миші", 800.0, 12, 50),
    ("Клавіатура K", "Клавіатури", 3000.0, 12, 10),
    ("Пилосос V", "Побутова техніка", 12000.0, 24, 3),
    ("Чайник T", "Побутова техніка", 1500.5, 12, 8),
    ("Праска P", "Побутова техніка", 1700.3, 12, 4),
    ("Чохол", "Аксесуари", 0.0, 0, 100),
    ("Кабель U", "Аксесуари", 99.99, 6, 7),
]

with open(sys.argv[1], "w", encoding="utf-8", newline="") as target:
    writer = csv.writer(target, lineterminator="\n")
    writer.writerow(["name", "category", "price", "warranty", "stock"])
    for number in range(1, 5001):
        name, category, price, warranty, stock = TEMPLATES[(number - 1) % len(TEMPLATES)]
        if number % 7 == 0:
            stock = 0
        writer.writerow([f"{name} {number}", category, price, warranty, stock])
PY

# run <side> <name> <arguments>: stores stdout, stderr and sets $code.
run() {
    local side=$1 name=$2 app
    shift 2
    if [ "$side" = old ]; then
        app=$bin_old/kzp-lab06
    else
        app=$bin_new/kzp-lab07
    fi
    "$app" "$@" >"$out/$side/$name.out" 2>"$out/$side/$name.err"
    code=$?
}

# compare <name> <expected exit code> <input> [<output, instead of the report path per side>]
compare() {
    local name=$1 expected=$2 input=$3 fixed=${4:-}
    local old_report=$out/old/$name.txt new_report=$out/new/$name.txt
    local old_code new_code report errors

    run old "$name" "$input" "${fixed:-$old_report}"
    old_code=$code
    run new "$name" "$input" "${fixed:-$new_report}"
    new_code=$code

    if [ "$expected" -eq 0 ]; then
        if cmp -s "$old_report" "$new_report"; then
            report=identical
        else
            report=DIFFERENT
        fi
    elif [ ! -e "$old_report" ] && [ ! -e "$new_report" ]; then
        report=absent
    else
        report=DIFFERENT
    fi

    if cmp -s "$out/old/$name.err" "$out/new/$name.err"; then
        errors=identical
    else
        errors=DIFFERENT
    fi

    echo "$name: old $old_code, new $new_code, report $report, stderr $errors" |
        tee -a "$out/summary.txt"

    if [ "$old_code" -ne "$expected" ] || [ "$new_code" -ne "$expected" ]; then
        check_failed "exit codes of scenario $name, expected $expected"
        cat "$out/old/$name.err" "$out/new/$name.err" >&2
    fi
    [ "$report" != DIFFERENT ] || check_failed "report of scenario $name"
    [ "$errors" = identical ] || check_failed "stderr of scenario $name"
}

before=$(hash_files "${fixtures[@]}") || fail "cannot hash the input files"

compare ok 0 data/input.csv
compare empty-selection 0 data/all-out-of-stock.csv
compare invalid 2 data/invalid.csv
compare missing 2 data/does-not-exist.csv
compare same-file 2 data/input.csv data/input.csv
compare generated 0 "$generated"

after=$(hash_files "${fixtures[@]}") || fail "cannot hash the input files"
[ "$before" = "$after" ] || check_failed "an input file changed"

[ "$failures" -eq 0 ] || fail "$failures check(s) failed"
echo "COMPARE OK"
exit 0
