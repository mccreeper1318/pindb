# PinDB database format

A `.pindb` file is a SQLite database. The custom extension identifies files intended for PinDB while retaining SQLite's transactional and portability benefits.

## Schema version 1

The `pindb_meta` table stores the database name, description, schema version, default view, delete-confirmation preference, backup limit, print preferences, and saved-view definitions. Saved views are metadata-only reusable search/filter/sort settings, so adding them does not require a new database schema version.

Each print preset uses a separate `pindb_meta` key named `print_preset:<name>`. Its versioned JSON value contains report settings, margins in points, ordered field IDs with types and relative widths, and an optional grouping field ID. PinDB reads the settings on demand so a damaged preset can be replaced or deleted independently. Existing files need no migration. Logical snapshots include these keys.

Field definitions are stored in `field_definitions`. Records use a stable row in `records` and field values in `record_values`. Removing a field cascades its values from current records.

Recently deleted entries remain in `records` with a `deleted_at` timestamp until restored or permanently removed.

Logical snapshots are stored in the `backup_*` tables. They include metadata, fields, records, deleted records, and values. The default retention limit is 10 snapshots.

## Migrations

PinDB reads `schema_version` before opening a database. A file created by a newer unsupported schema is rejected without modification. Before an older schema is upgraded, an untouched copy is placed beside the original with a `.pre-migration-<timestamp>.pindb` suffix.
