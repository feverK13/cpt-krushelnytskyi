# Lab 5 baseline

Console output of the released v1.3.0 build on `data/input.csv` and `data/queries-demo.csv`,
taken before any Lab 5 change. The sources equal commit `2ab4665` (v1.3.0); only docs-only
commits follow it.
Lab 5 must keep the default output byte-identical. The `--queries` output changes only through
#82 (warehouse value by category), nothing else.

- `output.txt`: default run on `data/input.csv`.
- `output-warranty-cost.txt`: run with `--warranty-cost` on `data/input.csv`.
- `output-queries.txt`: run with `--queries` on `data/queries-demo.csv`.
- `output-queries-find.txt`: run with `--queries --find "Чайник T"` on `data/queries-demo.csv`.

Commands, from the repository root, after `./mvnw -B clean verify`:

```
java -Dfile.encoding=UTF-8 -cp target/classes ua.lpnu.kzp.Main --output out/report.txt > docs/baseline/lab5/output.txt
java -Dfile.encoding=UTF-8 -cp target/classes ua.lpnu.kzp.Main --output out/report.txt --warranty-cost > docs/baseline/lab5/output-warranty-cost.txt
java -Dfile.encoding=UTF-8 -cp target/classes ua.lpnu.kzp.Main --input data/queries-demo.csv --output out/report.txt --queries > docs/baseline/lab5/output-queries.txt
java -Dfile.encoding=UTF-8 -cp target/classes ua.lpnu.kzp.Main --input data/queries-demo.csv --output out/report.txt --queries --find "Чайник T" > docs/baseline/lab5/output-queries-find.txt
```

All runs exit with code 0. Line endings are LF (the console writes CRLF on Windows; the files
are normalised to LF, as in `docs/baseline/lab4/`). The input path is printed as written on
Windows (`data\input.csv`, `data\queries-demo.csv`).
