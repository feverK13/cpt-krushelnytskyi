# Lab 4 baseline

Console output of the Lab 3 build on `data/input.csv`, taken before any Lab 4 change.
Built from commit `e1d9e89` (main after the Lab 3 report), version 1.2.0.
Lab 4 must keep this output byte-identical.

- `output.txt`: default run; identical to `docs/baseline/lab3/output.txt`.
- `output-warranty-cost.txt`: run with `--warranty-cost`; identical to
  `docs/baseline/lab3/output-warranty-cost.txt`.

Commands, from the repository root, after `./mvnw -B clean verify`:

```
java -Dfile.encoding=UTF-8 -cp target/classes ua.lpnu.kzp.Main --output out/report.txt > docs/baseline/lab4/output.txt
java -Dfile.encoding=UTF-8 -cp target/classes ua.lpnu.kzp.Main --output out/report.txt --warranty-cost > docs/baseline/lab4/output-warranty-cost.txt
```

Stream queries section (#70, two-level block #71), generated from the build with `--queries` on `data/queries-demo.csv`:

- `output-queries.txt`: run with `--queries`.
- `output-queries-find.txt`: run with `--queries --find "Чайник T"`.

```
java -Dfile.encoding=UTF-8 -cp target/classes ua.lpnu.kzp.Main --input data/queries-demo.csv --output out/report.txt --queries > docs/baseline/lab4/output-queries.txt
java -Dfile.encoding=UTF-8 -cp target/classes ua.lpnu.kzp.Main --input data/queries-demo.csv --output out/report.txt --queries --find "Чайник T" > docs/baseline/lab4/output-queries-find.txt
```

All runs exit with code 0. Line endings are LF (the console writes CRLF on Windows; the files
are normalised to LF, as in `docs/baseline/lab3/`). The input path is printed as written on
Windows (`data\input.csv`).
