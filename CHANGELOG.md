# Changelog

All notable changes to **clj-helper** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [0.3.0]

### Added
- **`clj-helper.tree`** (CLJ/CLJS): Cross-platform ID-path-addressed hierarchical tree navigation and transformation utilities (`id=?`, `get-node`, `parent-path`, `parent-node`, `next-sibling-path`, `prev-sibling-path`, `insert-node`, `update-node`, `remove-node`, `move-node`, `collect-vals`, `flatten-paths`).
- **`clj-helper.log`** (JVM): Lightweight, thread-safe structured logger with dual console and size-rotating file output (`.1`..`.N`), log-level filtering (`:debug`/`:info`/`:warn`/`:error`/`:off`), `env->config`, `with-config`, structured data maps, and `Throwable` stacktrace formatting.
- **`clj-helper.order`** (CLJ/CLJS): Cross-platform Base-62 lexicographical fractional indexing (`pos-between`, `pos-after`, `pos-before`, `initial-positions`, `valid-position?`, `reorder-position`) for single-delta CRDT/sync and drag-and-drop list ordering.
- **`clj-helper.date`** (CLJ/CLJS): Zero-dependency ISO-8601 (`YYYY-MM-DD`) calendar date utilities (`today-iso`, `parse-iso-date`, `format-iso-date`, `valid-iso-date?`, `iso->epoch-day`, `epoch-day->iso`, `days-between`, `add-days`, `overdue?`).
- **`clj-helper.env`** (JVM): Added `.env` file parser (`parse-dotenv`, `load-dotenv`) and typed environment lookups (`env-str`, `env-int`, `env-bool`, `env-kw` with optional allowed-set validation, and `env-csv` with `:lower-case?` and `:as-set?`).
- **`clj-helper.url`** (CLJ/CLJS): Added hostname extraction (`extract-host`), UTF-8 percent-encoding/decoding (`encode-uri-component`, `decode-uri-component`), and query string building/parsing (`build-query-string`, `parse-query-string`).
- **`clj-helper.crypto`** (CLJ/CLJS): Added cross-platform CSPRNG token helpers (`random-bytes`, `random-hex`, `random-token`) and timing-safe string comparison (`constant-time=?`).
- **`clj-helper.i18n`** (CLJ/CLJS): Added global dictionary registry (`set-dictionary!`, `register-dictionary!`, `clear-dictionary!`, `get-dictionary`), `tr` / `tr-in` lookup helpers, single-pass string interpolation (`format-str` supporting `%s`, `%1$s`, `{0}`, `{key}`), and regional locale normalization.

### Fixed
- **`clj-helper.string`**: Shortened `unique-id` timestamp prefix to 17-character millisecond precision (`YYYYMMDDHHMMSSmmm`) and capped total output length at 30 characters so tags (e.g. `"-sess"`) are preserved and IDs fit inside `VARCHAR(32)` even when EDN-quoted.

---

## [0.2.0] - 2026-10-27

### Changed
- Improved map extractor helpers (`->getter`, `key-equals?`) with nested path and function support.
- Improved binary byte buffer handling and UTF-8 encoding/decoding reliability.
- Updated Maven repository configuration and GitLab CI deploy pipeline.

---

## [0.1.0] - 2026-09-12

### Added
- Migrated library to `de.bburke/clj-helper` namespace under Eclipse Public License 2.0 (EPL-2.0).
- Integrated `clj-helper.i18n` map-based internationalization with dynamic scoping (`with-lang`), custom resolvers, and fallback chains.
- Added `clj-helper.filter` (`filter-by-attrs` with wildcards, blacklists, and case-insensitive matching) and optimized `clj-helper.vector` utilities.
- Modernized `clj-helper.crypto` with `clj-commons/digest` and eliminated legacy dependencies; bumped Clojure LTS baseline.
- Added Codox API documentation generation and expanded cross-platform JVM/CLJS test coverage.
