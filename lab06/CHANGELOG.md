# Changelog

## 1.5.0 - 2026-12-20

### Added

- Loader for the store CSV (`load_records`) with row validation and `DataError` messages that name
  the line and the field.
- Analysis: selection of the products in stock, stock value by category, set of categories and a
  summary with the largest stock value.
- Text report and the `kzp-lab06` command line with exit codes 0 (success), 2 (data or argument
  error) and 1 (unexpected error).
- `--stream` option that processes the file row by row.
- CI on Ubuntu, Windows and macOS with a smoke test of the built wheel.
- Experiment script that compares the memory and time of the basic and the streaming mode.
