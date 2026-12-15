# Update system

PinDB checks the GitHub Releases API for `mccreeper1318/pindb`. Draft releases are ignored. Pre-releases are ignored unless the user enables them in Settings.

Supported tag forms include `0.3`, `v0.3.1`, `v.0.3.1`, `0.3.1.1`, and `0.3-beta.3`. Releases may use two to four numeric components; numeric components are compared numerically and pre-release identifiers use semantic-version ordering.

## Platform and package selection

- Windows x64 selects the Windows x64 `.exe` installer.
- macOS Apple Silicon selects the exact `-macos-arm64.pkg` suffix.
- From 0.5.0 Beta 5, Intel macOS, Linux and other architectures have no official native update path. Current source builds on unsupported platforms report that updates are unavailable; historical installations still match only compatible legacy assets.
- Wrong-architecture, unknown-architecture and unmarked macOS packages are rejected.
- Package assets must include `pindb` in the filename and match the platform/package rules.

Automatic installation requires a published SHA-256 checksum. Selection prefers the exact, case-sensitive `<package>.sha256` asset. If an exact checksum is not present, PinDB can use the matching platform aggregate (`checksums-linux.sha256`, `checksums-windows.sha256`, or `checksums-macos.sha256`) and finally the generic `checksums.sha256`. It never substitutes another platform's aggregate checksum file. Regardless of which checksum asset is used, its contents must include an exact, case-sensitive filename entry for the selected package. Bare hashes, path-prefixed names, case-normalized names, and unrelated single entries are rejected.

For legacy package tooling, Linux distribution classification reads `/etc/os-release`, with `/usr/lib/os-release` as a fallback. Windows and macOS are detected from the Java operating-system property. A release without a matching package and published checksum for the detected platform and architecture is not offered as an installable update.

## Native data and cache paths

### macOS

PinDB follows native macOS user directories:

- Configuration: `~/Library/Application Support/PinDB`
- State/diagnostics: `~/Library/Application Support/PinDB/State`
- Cache: `~/Library/Caches/PinDB`
- Downloaded update packages: `~/Library/Caches/PinDB/updates`

Legacy Mac fallback credential data from the earlier XDG-style config location is migrated by the application where supported.

### Windows

- Configuration: `%APPDATA%\PinDB`
- State/cache: `%LOCALAPPDATA%\PinDB`

### Linux

PinDB honors XDG configuration, state, and cache variables with the normal home-directory fallbacks.

## macOS installation and updates

Current macOS packages are self-contained `jpackage` PKGs for Apple Silicon ARM64 only. They include the private Java runtime and register `.pindb` files with the operating system.

The PKGs are **unsigned and not notarized**. Users should download only from the official GitHub Release, verify the accompanying SHA-256 checksum, and approve only that verified package through the normal macOS security/Installer flow. PinDB does not disable or bypass Gatekeeper.

For an in-application update:

1. PinDB chooses only the PKG matching the current Mac architecture.
2. The package downloads to `~/Library/Caches/PinDB/updates`.
3. PinDB requires and verifies the published SHA-256 checksum before installation can continue.
4. With administrator approval, `/usr/bin/osascript` runs a fixed staging command that creates a unique directory under `/private/var/tmp`.
5. The verified PKG is copied into that unique directory as `PinDB-verified-update.pkg`, owned by `root:wheel` and read-only to unprivileged users.
6. The staged package is SHA-256 verified again after the privileged copy.
7. PinDB independently verifies the expected staging path, ownership, permissions, root-owned staging directory, sticky staging root, and digest.
8. `/usr/bin/open` opens the protected PKG in macOS Installer from a background task so the JavaFX UI is not blocked while LaunchServices responds.
9. PinDB exits only after `/usr/bin/open` succeeds. The user completes the installation in Installer and then reopens PinDB manually.
10. Pending release notes are displayed on the next launch.

Each successful staging attempt schedules a detached privileged cleanup of its own unique staging directory after the configured recovery period. This keeps the package available temporarily for manual recovery without leaving root-owned update files indefinitely.

If the staging or Installer handoff fails after a protected package exists, the error dialog retains that protected path and presents the native recovery command:

```text
/usr/bin/open "/private/var/tmp/PinDB-verified-update.<unique>/PinDB-verified-update.pkg"
```

## Windows 11 installation and updates

Windows releases are self-contained unsigned x64 `.exe` installers produced by `jpackage` on a Windows GitHub Actions runner. They include the Java runtime and install per-user.

Starting with 0.3.2, the Windows application is isolated in the dedicated `%LOCALAPPDATA%\PinDB-App` install directory. The installer no longer provides arbitrary install-directory selection. This keeps application files separate from PinDB state/cache data in `%LOCALAPPDATA%\PinDB` and from user database/document folders. `.pindb` database files may still be stored anywhere the user chooses.

0.3.2 also begins a new Windows installer upgrade lineage. This intentionally prevents the 0.3.2 installer from automatically uninstalling legacy PinDB installations that may have been placed directly inside a general-purpose folder such as Documents. After 0.3.2 is installed and verified, legacy application files should be cleaned up only after backing up user data and confirming exactly which directory belonged to the old installation. Do not run a legacy uninstaller against a directory that also contains user files.

The installer provides Start Menu integration, registers `.pindb` files, and can offer a desktop shortcut. Starting with 0.5.0-beta.3, Windows launchers and file associations use a multi-resolution ICO generated from the shared PinDB website artwork. If an existing shortcut still shows the previous icon after a successful upgrade, Windows may be displaying a cached icon; reopen PinDB and recreate the shortcut from the installed launcher if necessary.

For an in-application Windows update, PinDB downloads the matching `.exe`, requires and verifies its SHA-256 checksum, prepares a same-user PowerShell handoff, closes database windows safely, and exits. The handoff waits for the original process to exit, checks authorization and verifies the installer SHA-256 again before launching it. Complete the installation and reopen PinDB manually. Handoff failures and installer exit codes are recorded under `%LOCALAPPDATA%\\PinDB\\State\\windows-update-<unique>\\handoff.log`.

For historical Windows builds through 0.5.0-beta.4, the mapping introduced in Beta 3 reserved a 1,000-value band per patch: alpha 1–99, beta 101–499, release candidate 501–899, stable 900 and hotfixes 901–999. For example, beta.3 maps to `0.5.103`, stable to `0.5.900`, and hotfix 0.5.0.1 to `0.5.901`. The Windows patch component is limited to 64; unsupported prerelease formats and out-of-range values are rejected. The published beta.1 and beta.2 installers both used `0.5.0`; the corrected beta.3 installer is newer than either. If an older updater cannot launch beta.3, close PinDB and manually install the checksum-verified official beta.3 EXE. The improved handoff takes effect once beta.3 is installed.

New Windows installers also override jpackage's default downgrade policy while retaining the upgrade UUID. Older published installers do not contain this override, so do not manually install an old release over a newer installation.

Beginning with 0.5.0-beta.5, Windows and Apple Silicon macOS use a shared, strictly increasing native installer counter independent of the semantic application version. Beta 4 retains Windows native version `0.5.104` and macOS native version `1.5.0`; test builds receive versions `2.0.1` through `2.9.99`, and official Beta 5 receives `2.10.0`. This avoids collisions without changing package identity or disabling Windows downgrade protection. The release plan and test installer procedure are documented in [ci-test-installers.md](ci-test-installers.md). Internal test versions are ignored as update targets, but an installed test build can receive newer official releases according to its update channel. For the one-time 0.3.2 migration, the new isolated installation is created without automatically removing a legacy custom-location installation. Later 0.3.2+ releases use the same isolated installer lineage for normal upgrades. Because the installer is currently unsigned, Windows may identify the publisher as unknown or display SmartScreen warnings. Users should obtain installers only from the official PinDB GitHub Release.

## Historical Linux installation (through 0.5.0 Beta 4)

The following describes legacy release behavior and retained unofficial packaging helpers, not an officially supported update path for current builds.

Updates always require approval. The selected package downloads to the user's XDG cache directory and is checksum-verified before installation. PinDB never runs scripts from that user-writable directory with elevated privileges.

- `pkexec` launches only the fixed `pindb-update-helper` shipped inside the root-owned native PinDB installation.
- The helper exposes only an `install` command accepting the package type, expected SHA-256 digest, and absolute downloaded-package path.
- The helper opens the package relative to a secure directory handle without following the final symbolic link, then copies from that open handle into a randomized `0700` root-owned directory under `/var/tmp`.
- The staged package is written with `0600` permissions and its SHA-256 digest is checked again before any package manager can open it.
- Debian packages are installed from the verified staged copy with `/usr/bin/apt-get`.
- Fedora RPMs are installed from the verified staged copy with `/usr/bin/dnf5`, falling back to `/usr/bin/dnf`.

Package replacement, symlink substitution, or modification between the desktop checksum and privileged installation therefore either leaves the already-open verified content unchanged or causes installation to stop with a checksum error. The package manager never receives the original user-writable cache path.

Before invoking the package manager, PinDB copies the existing `/opt/pindb` application directory. If the package-manager command fails, the updater restores those application files. Diagnostic details are written to the PinDB state directory.

After a successful Linux package installation, PinDB restarts the installed launcher and passes the release tag and release notes to the updated application.

## Historical Fedora Atomic desktops

Fedora Atomic variants such as Silverblue and Kinoite are detected through `VARIANT_ID` in `os-release`. PinDB can identify the RPM release asset, but its normal DNF-based automatic installer is disabled on those immutable systems. Users must install or update the RPM with `rpm-ostree` and reboot into the new deployment.

## Manual recovery

When installation fails, the error dialog retains the usable package when safe and shows the platform-appropriate manual command. Linux examples below apply to historical packages only.

```text
# Debian-family Linux
sudo apt install "/path/to/pindb.deb"

# Fedora traditional
sudo dnf install "/path/to/pindb.rpm"

# Fedora Atomic
sudo rpm-ostree install "/path/to/pindb.rpm"

# Windows
"C:\path\to\PinDB-version-windows-x64.exe"

# macOS protected staged package
/usr/bin/open "/private/var/tmp/PinDB-verified-update.<unique>/PinDB-verified-update.pkg"
```

## User checksum verification

Before manually installing any downloaded package, verify the package-specific checksum published on the same GitHub Release.

macOS:

```bash
shasum -a 256 -c PinDB-<version>-macos-arm64.pkg.sha256
```

Historical Linux packages:

```bash
sha256sum -c <package>.sha256
```

Windows PowerShell:

```powershell
Get-FileHash .\PinDB-<version>-windows-x64.exe -Algorithm SHA256
Get-Content .\PinDB-<version>-windows-x64.exe.sha256
```

The calculated hexadecimal digest must match the published checksum exactly.
