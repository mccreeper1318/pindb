# PinDB

PinDB is a desktop personal database application for organizing structured information without writing SQL or running a separate database server.

Each database is stored as a portable SQLite file with the `.pindb` extension. A single file contains its field definitions, entries, display preferences, deleted records, internal backups, and embedded documents.

From 0.5.0 Beta 5, PinDB provides self-contained native packages for Windows 11 x64 and macOS Apple Silicon (ARM64). Official packages include a private Java runtime, so Java does not need to be installed separately for normal use.

## Download and install

Download the newest package for your operating system from the [PinDB Releases](https://github.com/mccreeper1318/pindb/releases) page.

- **Windows 11 x64:** `PinDB-<version>-windows-x64.exe`
- **macOS Apple Silicon:** `PinDB-<version>-macos-arm64.pkg`
> **Platform support:** Official Intel Mac and Linux packages are discontinued starting with 0.5.0 Beta 5. Earlier releases remain available in the release archive. Existing installations and databases are not removed; source builds on other platforms are unofficial and not guaranteed.

Download the matching `.sha256` file with the package and verify it before installation.

### Windows 11

Run the Windows x64 `.exe` installer normally. PinDB installs per-user, provides Start Menu integration, can create a desktop shortcut, and associates `.pindb` files with PinDB.

The Windows installer is currently unsigned, so Windows may show an unknown-publisher or SmartScreen warning. Only use installers from the official PinDB GitHub Release and verify the published SHA-256 checksum before continuing.

### macOS

Use the `-macos-arm64.pkg` installer on an Apple Silicon (M-series) Mac.

PinDB macOS packages are **unsigned and not notarized**. macOS may warn that the package cannot be verified or that it came from an unidentified developer. Before opening it:

1. Download the `.pkg` and matching `.pkg.sha256` file from the same official GitHub Release.
2. In Terminal, change to the download folder and run:

```bash
shasum -a 256 -c PinDB-<version>-macos-arm64.pkg.sha256
```

The command must report `OK`.

3. Open the verified PKG in Finder. If macOS blocks the unsigned package, use the normal macOS security prompt or **System Settings → Privacy & Security** to approve that specific verified package. Do not disable Gatekeeper globally.
4. Complete installation in macOS Installer, then launch PinDB from Applications/Finder.

The package registers `.pindb` files so databases can be opened directly from Finder.

Installing a newer native package upgrades PinDB while preserving databases stored in user-selected folders.

## Getting started

1. Launch PinDB.
2. Select **Create New Database**.
3. Enter a database name and choose where the `.pindb` file should be saved.
4. Add the fields needed for the information you want to track.
5. Select **Create Database**.
6. Use the **+** button to begin adding entries.

Existing `.pindb` files can be opened from the launcher, the recent-databases list, Windows File Explorer, or macOS Finder.

## Features

### Portable personal databases

- One portable `.pindb` file per database.
- Multiple databases can be opened in independent windows.
- Changes are saved automatically.
- Table and record views are remembered per database.
- SQLite WAL data is checkpointed during normal shutdown so a closed database can be copied safely.
- Invalid, damaged, incomplete, and newer-format databases receive targeted diagnostics.

### Custom fields

PinDB supports text, multiline text, number, currency, date, date/time, yes/no, dropdown, and embedded-document fields. Fields can use required values, defaults, numeric ranges, uniqueness requirements, text limits, dropdown choices, and summaries where supported.

### Entries and organization

- Add, edit, delete, restore, and permanently remove entries.
- Search visible field values.
- Sort table columns and create field-specific filters.
- Save commonly used search, filter, and sort setups as database-specific **Saved Views**.
- Rename, update, apply, or delete saved views, with safe handling when referenced fields later change.
- Switch between table and record views.
- Use **Add & Add Another** for repeated entry.

### Embedded documents

Document fields store the original file inside the `.pindb` database. Embedded documents are limited to **50 MiB per file** so document operations remain bounded. PinDB can preview PDF, DOCX, plain-text/common text files, and common image formats. PDF pages are rendered lazily as they are viewed rather than all at once. Stored documents can also be printed, saved as copies, or opened with the system application.

### Summaries, printing, and CSV

- Sum, average, minimum, maximum, and entry-count summaries where supported.
- CSV import and export.
- Printable column or record layouts with an optional custom report title.
- Save, load, rename, update, and delete print presets in each database. Presets remember report formatting and field choices while using the currently visible records.
- Optional grouping by a field, with continuation headings, per-group subtotals and separate overall report summaries.
- Portrait/landscape, headings, database names, dates, page numbers, and summaries.
- Custom report field ordering without changing the database's normal field order.
- Relative print column widths that automatically scale to the selected page size and orientation.
- Custom top, bottom, left, and right print margins in inches, with Narrow (0.5 in, default), Normal (1 in), and Wide (1.5 in) presets.
- Full-sheet print preview shows effective margins after applying printer minimums; column widths and pagination adjust to the available area.
- Return from preview to print settings, adjust the layout, and preview again.
- Printing of the currently visible searched/filtered result set.

### Backups and recovery

PinDB stores timestamped logical backups inside each database, including embedded documents, and can restore a selected snapshot. It also creates an external safety copy before schema migration. Keep separate external backups of important `.pindb` files as part of a normal backup routine.

## Updates and release history

PinDB checks GitHub Releases for new versions. Stable updates are checked by default; pre-release updates can be enabled in Settings.

### Windows 11

PinDB selects the Windows x64 `.exe`, downloads it to the local application cache, verifies the published SHA-256 checksum, launches the verified installer, and exits.

### macOS

PinDB selects the Apple Silicon PKG only on ARM64 macOS. Unknown, wrong-architecture, or unmarked Mac packages are rejected.

For an accepted update PinDB:

1. Downloads the matching PKG into `~/Library/Caches/PinDB/updates`.
2. Requires and verifies its published SHA-256 checksum.
3. Requests administrator approval to copy the verified package into a unique, root-owned protected staging directory under `/private/var/tmp`.
4. Re-verifies the staged package before handing it to `/usr/bin/open`.
5. Opens the protected PKG in macOS Installer and exits PinDB.
6. Leaves the protected package available temporarily for recovery, then removes the staging directory automatically.

Complete the installation in macOS Installer and **reopen PinDB manually**. Pending release notes are shown on the next launch. PinDB does not silently bypass Gatekeeper, code-signing, or notarization checks.

### Historical platforms

Current source builds on unsupported platforms do not offer automatic native-package updates. Earlier Intel Mac and Linux installations only select compatible historical assets, and cannot install the new Windows or Apple Silicon packages.

Previous release notes are available under **Help → PinDB Help → Updates**.

## Native application paths

### macOS

- Configuration: `~/Library/Application Support/PinDB`
- State and diagnostics: `~/Library/Application Support/PinDB/State`
- Cache/update downloads: `~/Library/Caches/PinDB`

### Windows

- Configuration: `%APPDATA%\PinDB`
- State/cache: `%LOCALAPPDATA%\PinDB`

### Linux (unofficial/source builds)

PinDB honors the normal XDG configuration, state, and cache locations, with standard home-directory fallbacks.

## In-application bug reporting

Select **Report Bug** from the launcher or **Help → Report a Bug…** from an open database window. A GitHub account is required. PinDB uses GitHub device authorization and does not automatically include database contents, embedded documents, document filenames, database filenames, or personal file paths in reports.

## Data compatibility

New PinDB versions may migrate databases created by earlier versions. Before a schema migration, PinDB creates a file similar to:

```text
Database.pre-migration-20260730-123456.pindb
```

Older PinDB versions may not be able to open a database after it has been migrated by a newer version.

## Current limitations

- Windows packages currently target Windows 11 x64.
- macOS packages target Apple Silicon ARM64; Mac packages are unsigned and not notarized.
- Windows packages are also currently unsigned.
- Intel Mac and Linux native packages are historical only; new source builds on unsupported platforms have no official update path.
- Database encryption is not currently included.
- Embedded document previews are not intended to reproduce every detail of a full office suite.
- A GitHub account and internet connection are required to submit a bug report from inside PinDB.

PinDB is still an early-stage application. Keep external backups of important databases and verify exported or printed information before relying on it for legal, medical, tax, or financial records.

# Building from source

## Requirements

All builds require Git and JDK 25, including `jpackage`. PinDB uses the included Gradle wrapper, so a system-wide Gradle installation is not required.

Additional platform requirements (Linux and Intel Mac packaging tasks are retained for unofficial builds):

- Debian packaging: `dpkg`, `dpkg-deb`, and `fakeroot`.
- RPM packaging: `rpm-build` / `rpmbuild`.
- Windows packaging: Windows x64 plus WiX as required by `jpackage`.
- macOS packaging: a native Mac runner/system. ARM64 packages must be built on Apple Silicon and x64 packages on Intel.

JavaFX, SQLite JDBC, Apache PDFBox, Apache POI, JUnit, and other Java dependencies are downloaded automatically from Maven Central.

## Clone and test

```bash
git clone https://github.com/mccreeper1318/pindb.git
cd pindb
git switch dev
chmod +x gradlew
./gradlew clean test
```

On Windows use `gradlew.bat` instead of `./gradlew`.

## Run from source

```bash
./gradlew run -PappVersion=0.3
```

## Build native packages

Windows x64:

```powershell
.\gradlew.bat clean test packageWindows -PappVersion=0.3
```

macOS Apple Silicon:

```bash
./gradlew clean test packageMacPkg -PappVersion=0.3
```

Debian-family Linux (unofficial):

```bash
./gradlew clean test packageDeb -PappVersion=0.3
```

Fedora/RPM system (unofficial):

```bash
./gradlew clean test packageRpm -PappVersion=0.3
```

Packages are written under `build/packages/` and include a private runtime generated by `jpackage`.

Application branding uses `src/main/resources/org/pindb/app/icon.png`, copied from `gh-pages/assets/icon.png`. When updating the website artwork, synchronize that PNG as well. Windows ICO frames (16–256 px) and macOS ICNS resources are generated during packaging; Debian and Fedora use the shared PNG directly.

## Release builds

Pushing a release tag triggers the coordinator, which dispatches Windows and Apple Silicon macOS builds and publishes only after both succeed and all four assets are checksum-verified:

```text
PinDB-<version>-windows-x64.exe
PinDB-<version>-windows-x64.exe.sha256
PinDB-<version>-macos-arm64.pkg
PinDB-<version>-macos-arm64.pkg.sha256
```

Linux-hosted CI runs Java/JavaFX regression tests and coverage checks without building native Linux installers.

See:

- [CI test installers](docs/ci-test-installers.md)
- [Release process](docs/release-process.md)
- [Update-system design](docs/update-system.md)
- [macOS acceptance testing](docs/macos-acceptance-testing.md)
- [Changelog](CHANGELOG.md)

## Reporting problems and contributing

Use [GitHub Issues](https://github.com/mccreeper1318/pindb/issues) for reproducible bugs and feature requests. Include the PinDB version, operating system/version, package type (`.exe`, `.pkg`, `.deb`, or `.rpm`), reproduction steps, expected behavior, actual behavior, and relevant error messages or logs.

Before submitting code changes, run the test suite appropriate for your platform. Keep changes focused and do not commit real `.pindb` files or documents containing private information.
