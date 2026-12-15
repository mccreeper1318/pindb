# Fedora testing checklist

**Historical reference:** Official Fedora RPM releases ended with 0.5.0 Beta 4. This checklist remains for older releases and unofficial source builds; it is no longer a release gate.

## Build verification

- Run `./gradlew clean test packageRpm -PappVersion=<version>` on Fedora.
- Confirm exactly one `.rpm` is written to `build/packages/`.
- Inspect metadata with `rpm -qpi build/packages/*.rpm`.
- Inspect installed paths with `rpm -qpl build/packages/*.rpm`.
- Confirm the package contains one executable `pindb-update-helper` under PinDB's `bin` directory.
- Inspect package scripts with `rpm -qp --scripts build/packages/*.rpm`; confirm the pre-uninstall script removes desktop integration only when `$1` is `0` and contains no nested `rpm -q` ownership lookup.
- Confirm the package version and release match the GitHub release tag.
- Generate and verify the package SHA-256 checksum.

## Fresh installation

- Test on a current Fedora Workstation installation.
- Test on the current Fedora KDE edition or spin.
- Install graphically through Software or Discover.
- Install from a terminal with `sudo dnf install ./pindb-*.x86_64.rpm`.
- Confirm PinDB appears in the application menu under Office.
- Confirm the PinDB icon is displayed correctly.
- Confirm `.pindb` files open by double-clicking them.
- Confirm uninstalling PinDB does not delete databases stored in user folders.

## Application behavior

- Create, save, close, and reopen a database.
- Open a database created on a Debian-family installation.
- Test table and record-card views.
- Open each **File**, **Database**, **View**, and **Help** menu and confirm the drop-down appears directly beneath the menu bar rather than being offset farther down the window.
- Test CSV import and export.
- Test PDF, DOCX, text, and image document previews.
- Test database printing through Fedora's configured printer system.
- If JavaFX printer discovery is unavailable, confirm PinDB's system Java/CUPS fallback still finds the configured printer and opens a print dialog.
- Test document printing.
- Test GitHub device authorization and in-application bug reporting.
- Confirm configuration, cache, and state files use the normal XDG user directories.
- Close a modified database normally, copy only the `.pindb` file to another location, and confirm the copied database opens with all records and embedded documents intact.

## Automatic update

- Publish a private or pre-release RPM and matching checksum asset.
- Enable pre-release updates in PinDB when testing a beta.
- Confirm Fedora selects the RPM rather than the Debian package.
- Confirm the correct x86-64 asset is selected when multiple architectures exist.
- Confirm PinDB prefers `dnf5` and falls back to `dnf` when required.
- Confirm the `pkexec` administrator prompt appears.
- Confirm the privileged command launches the packaged `pindb-update-helper`, never a script under the user's cache directory.
- Complete a successful RPM-to-RPM update.
- Confirm PinDB restarts and displays the release notes.
- Confirm the updated PinDB desktop entry remains in the application menu after the upgrade.
- Remove PinDB with DNF and confirm the uninstall prints no RPM transaction-lock errors.
- Test a deliberately invalid checksum and confirm installation is refused.
- Replace the downloaded RPM after desktop-side checksum verification and confirm privileged staging refuses it.
- Substitute a symbolic link for the downloaded RPM and confirm the helper refuses it.
- Test a failed package-manager command and confirm the previous application files are preserved.
- Confirm the failure dialog shows the downloaded RPM, manual DNF command, and diagnostic log path.

## Fedora Atomic variants

- Test detection on Silverblue and Kinoite.
- Confirm PinDB does not attempt a DNF-based automatic installation.
- Confirm the user is directed to install the RPM with `rpm-ostree` and reboot.
