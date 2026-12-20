# Changelog

## 1.6.0 - 2026-12-20

### Added

- `Product` model with validated properties, `Laptop` and `Peripheral` with `support_cost()`, the
  `StockItem` protocol and `ranking_key`.
- Loader from CSV to objects with the same `DataError` messages as 1.5.0.
- Analysis through the protocol and the frozen `StockSummary`.
- Text report identical to 1.5.0 and the `kzp-lab07` command line with exit codes 0 (success),
  2 (data or argument error) and 1 (unexpected error), and the `--support` option.
- `ReportWriter` for safe report writing.
- CI with a smoke test of the built wheel and a comparison with the 1.5.0 reports.
- Script that compares the memory use of dictionaries, objects and objects with `__slots__`.

### Removed

- The `--stream` option of 1.5.0 is not carried over.
