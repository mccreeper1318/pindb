# Changelog

## 0.5.0

### Added
- Added named print presets for each database, with reusable report formatting, margins, fields, and grouping, plus warnings when fields change (Issue #145).
- Added optional report grouping by field value, with continuation headings, blank-value groups, independent group subtotals and overall summaries, and support for custom print layouts and preview (Issue #144).
- Added customizable print page margins with half-inch (Narrow) defaults, standard presets, printer-aware validation, and full-sheet preview with automatic column width and pagination adjustments (Issue #215).
- Added downloadable Windows x64 and macOS ARM64 CI test installers with SHA-256 checksums and reserved native versions that support sequential upgrades back to official releases (Issue #217).
- Added optional custom report titles for printing, with database-name fallback, matching preview and final output, and title settings retained when returning from preview (Issue #143).
- Added a page-by-page print preview using the same generated page layout as the final print job, with page count/navigation and the ability to return to print settings, make changes, and preview again before submitting the job (Issue #140).
- Added custom print field ordering so selected report fields can be rearranged independently of the database's normal field order, with the configured order carried through preview and final printing (Issue #141).
- Added configurable relative column widths for printed column reports, automatically scaled to the available printable width with minimum-width protection, consistent wrapping, and matching preview/final output (Issue #142).

### Changed
- Updated Apache POI (poi-ooxml) from 6.0.0 to 6.0.1 (PR #225).
- Limited new official installers to Windows x64 and macOS Apple Silicon, retaining Linux-hosted regression tests and historical release assets (Issue #218).
- Updated SQLite JDBC from 3.54.1.0 to 3.55.0.0 (PR #212).
- Updated the Gradle wrapper from 9.9.3 to 9.9.4 (PR #213).
- Refreshed PinDB application, launcher, and database file icons across Windows, macOS and Linux using the current website artwork (Issue #205).
- Updated the Gradle wrapper from 9.9.2 to 9.9.3 (PR #198).

### Fixed
- Fixed Windows and macOS test installers so each new build upgrades over the latest published release and the preceding test build (PR #234).
- Fixed the System theme so PinDB matches the desktop at startup and switches between light and dark while open (Issue #231).
- Allocated the Beta 6 installer version range and updated native upgrade tests so Beta 5 installations can upgrade safely.
- Fixed printed table borders extending into unused page space by keeping tables aligned to the top and ending their borders at the last populated row (Issue #214).
- Fixed Fedora CI and release Gradle cache path mismatches so dependency and wrapper caches are saved from the actual build directory (Issue #201).
- Fixed generic Java icons on Windows launchers and shortcuts by packaging a multi-resolution native PinDB ICO and matching file association icon (Issue #204).
- Fixed unreadable dropdown labels and menu items by applying consistent light and dark theme colors to closed controls, popup menus, and focused, selected and disabled states (Issue #203).
- Fixed Windows prerelease installer version collisions and deferred verified installer execution until PinDB has safely exited, with installer failure diagnostics (Issue #202).
- Fixed print output shifting and clipping after preview by isolating preview positioning from printable page geometry and using the validated printable area for native and fallback printing (Issue #197).

## 0.4.0

### Added
- Automatic updates now show release notes for every published version skipped between the installed version and the newly installed version, while respecting the selected stable or pre-release update channel (Issue #137).
- Expanded PinDB's built-in database templates with Collections, Household Belongings, Vehicle Maintenance, and system-neutral Tabletop RPG campaign/reference setups; improved Inventory and Contacts defaults; added template descriptions in the creation wizard; and added regression coverage for template-created databases (Issue #138).
- Added database-specific Saved Views for reusable search, filter, and sort setups, including rename, update, delete, persistence, and safe handling when referenced fields are removed or changed (Issue #139).

### Changed
- Updated the Gradle wrapper from 9.9.1 to 9.9.2 (PR #193).

## 0.3.3

### Fixed
- Fixed printed column tables so wrapped or multiline values expand the full row while keeping vertical and horizontal separators continuous across every cell (Issue #116).
- Hardened Linux release builds against transient Maven Central resolution failures by adding the CI Maven mirror and bounded dependency-resolution retries for Debian and Fedora release packaging.
- Treated a busy SQLite WAL checkpoint as best-effort when closing embedded document storage so transient readers no longer block database/window shutdown (Issue #62).

## 0.3.2

### Fixed
- Stopped automatic updates from selecting a package when the host architecture is unknown and show an unsupported-architecture message instead (Issue #46).
- Kept entry forms open when database validation or persistence fails so typed values can be corrected without re-entering them (Issue #47).
- Moved externally opened document copies into private PinDB-managed temporary sessions, cleaned stale copies after crashes, and now remove copies on viewer/application shutdown while opening system applications off the UI thread (Issue #48).
- Added spreadsheet-safe CSV exports that neutralize formula-like cells by default, with an explicitly selected raw-data mode for exact-value integrations (Issue #49).
- Isolated Windows application installs from user data folders and removed arbitrary install-directory selection (Issue #113).
- Prevented 0.3.2 from automatically removing legacy Windows installs that may be located inside user data folders (Issue #113).

### Changed
- Improved the Wayland-safe in-window menu with Alt mnemonics, arrow-key/focus navigation, submenu support, and accessibility metadata (Issue #50).
- Hardened CI with JavaFX UI smoke coverage, JaCoCo coverage enforcement, Linux package install/upgrade/uninstall tests, fixed Fedora 45 containers, and immutable GitHub Action pins (Issue #51).
- Windows CI now builds the installer and verifies its safe install-location configuration (Issue #113).
- Updated Apache POI from 5.5.1 to 6.0.0.
- Updated SQLite JDBC from 3.53.2.1 to 3.54.1.0.
- Updated SLF4J Simple from 2.0.17 to 2.0.20.
- Updated JUnit BOM from 5.13.4 to 6.1.3.
- Updated the Gradle wrapper from 9.6.1 to 9.9.1.
- Updated `actions/checkout` from v4 to v7.
- Updated `actions/setup-java` from v4 to v6.
- Updated `actions/upload-artifact` from v4 to v7.
- Updated `actions/download-artifact` from v4 to v8.

## 0.3.1.1

### Fixed
- Fixed Windows automatic updates failing to launch the verified per-user installer.

### Changed
- Added four-part hotfix version support for releases such as `0.3.1.1`.

## 0.3.1

### Fixed
- Fixed editing an existing entry from replacing blank dates with today, blank date-times with the current time, blank dropdowns with configured defaults, and blank optional Boolean values with `false` (Issue #37).
- Added regression coverage to ensure blank editor values remain blank during unrelated edits while configured defaults continue to apply to new entries (Issue #37).
- Fixed automatic Linux update restarts so every open database is closed and its pending SQLite WAL data is checkpointed before the replacement PinDB process is launched (Issue #38).
- Fixed database shutdown stopping at the first close failure; shutdown now attempts every resource, aggregates failures, keeps close operations idempotent, and blocks automatic restart when cleanup is not clean (Issue #38).
- Added defensive application-stop cleanup and regression coverage for aggregated shutdown failures (Issue #38).
- Fixed automatic updates being offered or started when the selected package has no published SHA-256 checksum asset (Issue #40).
- Tightened checksum verification so manifests must contain an exact, case-sensitive entry for the downloaded package filename; bare hashes, path-prefixed names, normalized near-matches, and unrelated single entries are rejected (Issue #40).
- Added regression coverage for checksum-less releases, exact checksum asset matching, aggregate manifests, and malformed or mismatched checksum entries (Issue #40).
- Fixed field edits so type, required, unique, numeric-limit, character-limit, and dropdown changes are preflighted against every active and Recently Deleted entry before metadata is changed (Issue #41).
- Added field-definition validation for defaults, numeric minimum/maximum ordering, dropdown membership, and required fields added to databases that already contain entries (Issue #41).
- Blocked unsafe transitions to or from Document fields when they would create filename-only documents or silently orphan embedded BLOBs, with regression coverage for document and constraint changes (Issue #41).
- Fixed CSV imports to stream rows instead of retaining the full file in memory and to insert all imported records in one transaction without per-record backup snapshots (Issue #42).
- CSV imports now build into a temporary database, checkpoint and validate it, then atomically publish the completed `.pindb` so failures never leave a partial destination file (Issue #42).
- Added duplicate-header rejection plus large-import and mid-import rollback regression coverage for CSV imports (Issue #42).
- Bounded embedded documents to 50 MiB per file, moved attachment loading/copying and document preview work off the JavaFX thread, and switched document BLOB writes to streams (Issue #43).
- Reworked PDF previewing to virtualize pages with a five-page cache and render pages lazily, with progress and cancellation for preview/copy/print operations (Issue #43).
- Fixed the Java/CUPS print fallback pre-rendering every page into memory; fallback pages are now rendered only when requested by the printer, with cancellable progress and multipage regression coverage (Issue #43).
- Made document Save Copy cancellation safe by writing to a sibling temporary file before replacing the selected destination, and made PDF-source shutdown non-blocking while a page render is still active (Issue #43).
- Hardened document loading against understated oversized SQLite BLOBs, late-completing cancelled PDF previews, render-lock page-count stalls, and failed external-open temporary copies (Issue #43).
- Fixed pre-migration safety copies so committed SQLite WAL data is fully checkpointed and verified before the untouched database copy is created (Issue #44).
- Changed release automation to build against a tag/draft release, run Debian/Fedora install smoke tests, verify all Linux/Windows/macOS packages and checksums, and publish only after the complete asset set succeeds (Issue #45).
- Fixed failed document-store shutdowns leaving a visible database window with its main database already closed.

## 0.3

### Added
- Added Windows 11 x64 support with a self-contained unsigned `.exe` installer and bundled Java runtime (Issue #34).
- Added per-user Windows installation, Start Menu integration, optional desktop shortcuts, install-directory selection, and `.pindb` file associations.
- Added Windows-aware configuration and state paths using `%APPDATA%` and `%LOCALAPPDATA%`.
- Added Windows release discovery, x64 matching, checksum verification, and verified installer launching.
- Added Windows release automation with WiX plus Windows-specific CI and regression coverage.
- Added native macOS configuration, state, and cache paths while migrating legacy fallback GitHub credentials from the former XDG config path (Issue #73).
- Added unsigned self-contained macOS PKG packaging for Intel and Apple Silicon with `.pindb` file associations and normalized release filenames (Issue #74).
- Added native macOS Finder/Dock icon resources and verified `.pindb` open-by-file launch handling (Issue #75).
- Added architecture-matched, checksum-verified automatic macOS updates with protected root-owned staging and deferred cleanup before native Installer handoff (Issue #76).
- Added native Intel and Apple Silicon macOS CI with PKG architecture, metadata, runtime, and `.pindb` association verification (Issue #77).
- Added automatic Intel and Apple Silicon macOS release builds with package-specific SHA-256 assets and safe GitHub Release rebuilds (Issue #78).
- Added macOS updater parity regression coverage and a two-architecture manual acceptance checklist for the 0.3 release (Issue #79).

### Changed
- Extended native package handling across Debian, Fedora, and Windows packages.
- Generalized operating-system and native-package handling to prepare macOS `.pkg` support (Issue #72).
- Updated architecture detection to recognize Windows `x64` release assets.
- Updated the main CI workflow to run on direct pushes to `dev`.
- Aligned Windows CI push coverage with `dev`, `main`, and pull requests (Issue #77).
- Limited release tags to two or three numeric version components for consistent cross-platform packaging.
- Documented macOS installation, updates, release assets, signing limitations, and website support for 0.3 (Issue #80).

### Fixed
- Fixed the Windows installer package task and hardened installer verification.
- Fixed Windows release rebuilds so verified installer/checksum replacements are staged and swapped transactionally instead of destructively clobbering published assets.
- Fixed Windows update guidance to accurately require completing the installer and reopening PinDB manually.
- Fixed Windows CI failures caused by Linux-only privileged updater tests and Linux-specific path assertions.
- Fixed fallback GitHub credential storage on Windows by using owner-only ACLs (Issue #65).
- Fixed Windows credential staging so inherited ACL entries cannot expose token data before permissions are restricted (Issue #68).
- Expanded credential fallback tests for Linux permissions, Windows ACLs, protected staging, and cleanup.
- Fixed dark-mode styling for Settings, Help, Bug Report, and update-status popups (Issue #70).

## 0.2.1

### Added
- Added clearer database-open diagnostics for invalid, damaged, incomplete, and newer-version databases (Issue #26).
- Added recovery guidance for incomplete or damaged `.pindb` files (Issue #26).
- Added a Java/CUPS printing fallback when JavaFX cannot discover a configured Linux printer (Issue #32).
- Added regression coverage for database diagnostics, portable copies, document rollback, and credential permissions.
- Added a package-installed privileged update helper for Debian and Fedora packages (Issue #36).
- Added updater security tests for package replacement, symlinks, checksum races, and helper packaging.
- Added Fedora package regression checks for safe RPM upgrades and uninstalls.
- Added post-update version matching and release-note handoff regression coverage.
- Added regression coverage for oversized release notes and legacy pending-note migration.

### Changed
- PinDB now checkpoints and truncates SQLite WAL data during normal shutdown for safer portable database copies (Issue #26).
- Upgraded the packaged runtime and build toolchain to Java 25 with JavaFX 25.0.3.
- Updated Debian and Fedora CI and release builds to use Temurin Java 25.
- Replaced native JavaFX menu popups with in-window drop-down panels on affected Linux desktops (Issue #31).
- Pending release notes now use target-version files with atomic replacement where supported and legacy fallback compatibility.

### Fixed
- Fixed record values and embedded documents becoming inconsistent after document transaction failures (Issue #28).
- Fixed fallback GitHub credentials being written before owner-only permissions were applied (Issue #29).
- Fixed GitHub keyring I/O failures incorrectly marking the worker thread as interrupted (Issue #30).
- Fixed Linux menu drop-downs appearing far below the menu bar on affected desktops (Issue #31).
- Fixed printing reporting no printer when the system print service could still find one (Issue #32).
- Fixed RPM upgrades unregistering the PinDB desktop entry (Issue #33).
- Fixed RPM uninstall scripts causing nested RPM lock errors during DNF removal (Issue #33).
- Fixed the custom Fedora RPM specification being ignored by `jpackage` (Issue #33).
- Fixed post-update restart failures caused by package cleanup or attached output streams (Issue #33).
- Fixed unreadable Markdown release-note text in the dark theme (Issue #33).
- Fixed restoring the oldest retained backup from erasing the active database during snapshot pruning (Issue #35).
- Fixed the updater executing user-writable content as root by using a fixed privileged helper and protected staging (Issue #36).
- Fixed automatic package installation to require and re-verify published SHA-256 checksums before APT or DNF runs (Issue #36).
- Fixed the post-update launcher starting before the old updater process had exited (Issue #55).
- Fixed release notes disappearing when restart or temporary-note handoff failed.
- Fixed large release notes exceeding Java `Preferences` limits by storing them in state files (Issue #57).
- Fixed pending release notes being consumed by the wrong running version (Issue #58).
- Fixed concurrent updates pairing the wrong release tag and changelog body (Issue #59).
- Fixed transient read failures deleting the only pending release-note fallback (Issue #60).
- Added regression coverage for version mismatches, concurrent pending notes, and retryable read failures.

## 0.2

### Added
- Added a **Document** field type that stores original files inside `.pindb` databases.
- Added clickable document filenames and an in-app viewer for PDF, DOCX, text, and common images.
- Added printing, Save Copy, and system-application actions to the document viewer.
- Added embedded-document support to logical database backups.
- Added an update-history browser with online refresh, local caching, and bundled offline notes.
- Added an in-app GitHub bug reporter with device authorization.
- Added privacy-conscious diagnostics that exclude database contents, embedded files, filenames, and personal paths.
- Added secure GitHub authorization storage through the Linux keyring with an owner-only file fallback.
- Added self-contained RPM packaging for traditional Fedora-family systems.
- Added Fedora distribution detection and architecture-aware Debian and RPM release selection.
- Added automatic Fedora updates through `dnf5` or `dnf` with checksum verification and restart support.
- Added Fedora Atomic detection with a manual `rpm-ostree` installation path.
- Added Fedora CI and release jobs plus Fedora-specific regression coverage.

### Fixed
- Fixed CSV imports preserving display-formatted dates instead of PinDB's internal format (Issue #12).
- Fixed typed DatePicker values being replaced when Enter saved an entry (Issue #13).
- Fixed printed summaries being clipped instead of continuing onto later pages (Issue #16).
- Fixed table-print pagination using a different wrap width than the rendered table (Issue #17).
- Fixed GitHub authorization blocking the JavaFX thread while opening the browser (Issue #18).
- Added a visible device code and copyable authorization fallback when the browser cannot open (Issue #18).
- Fixed the About dialog referring specifically to Version 0.1 in the encryption notice (Issue #19).
- Fixed authorization and submission dialogs closing, disabling, or displaying empty confirmations incorrectly (Issues #20-#22).
- Fixed Fedora 44 RPM builds by using Temurin Java instead of unavailable Fedora Java packages.
- Fixed RPM verification assuming the generated desktop entry lived under an `applications` directory.

## 0.1.1

### Added
- Added an **Add & Add Another** action for faster entry creation.
- Added optional printing of configured field summaries for visible entries.
- Added persistent updater diagnostics at `~/.local/state/pindb/update-error.log`.
- Added a plain-text fallback when Markdown release-note rendering fails.
- Added updater regression tests for launcher discovery and checksum filename handling.

### Changed
- Reworked print pagination to account for wrapped content and reserved header and footer space.
- Improved printer page-layout selection and print failure messaging.
- Replaced platform-managed entry dialog buttons with a fixed **Cancel**, **Add & Add Another**, **Add Entry** layout.
- Switched automatic Linux updates to use `apt-get` through `pkexec`.
- Updated launcher detection to recognize the packaged `/opt/pindb/pindb/bin/PinDB` path.
- Updated checksum verification to accept normalized, directory-prefixed, and single unambiguous entries.
- Updated release packaging so `.deb` filenames and checksum entries always match.

### Fixed
- Fixed the new-entry dialog so Cancel, Escape, and the title-bar close button work correctly (Issue #9).
- Fixed a duplicate **Cancel** button in the new-entry dialog.
- Fixed the post-update release-notes window so notes remain readable and scrollable.
- Fixed update failure alerts appearing before the progress dialog had closed.
- Replaced the blank custom update failure dialog with a populated standard error alert.

## 0.1

### Added
- Added the PinDB JavaFX launcher and multi-window database workspace.
- Added SQLite-backed `.pindb` files for fields, entries, view preferences, trash, and internal backups.
- Added eight initial field types and validation rules.
- Added editable table and record views with summaries, search, sorting, and filtering.
- Added Recently Deleted recovery and internal backup restoration.
- Added CSV import and export plus formatted printing.
- Added configurable GitHub Release update checks with stable and pre-release channels.
- Added self-contained Debian packaging and automated GitHub build and release workflows.
