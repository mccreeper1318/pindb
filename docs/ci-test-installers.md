# CI test installers

Starting with 0.5.0 Beta 5, the **Native Installer CI** workflow assigns one shared application version and native installer version to its Windows x64 and macOS ARM64 jobs. Linux-hosted Java/JavaFX tests remain independent.

## Installing a PR build

1. Open the pull request's Checks tab and select the successful Native Installer CI run (or open it in Actions).
2. On the run summary, download the `pindb-test-<version>-<platform>-<commit>-attempt-<number>` artifact for your operating system. Artifacts contain the installer and its SHA-256 file and expire after 14 days. The commit identifier is the actual checked-out CI commit (normally the PR merge commit).
3. Extract the ZIP and verify the installer checksum before installation.

Windows PowerShell:

```powershell
Get-FileHash .\PinDB-<version>-windows-x64.exe -Algorithm SHA256
Get-Content .\PinDB-<version>-windows-x64.exe.sha256
```

macOS Terminal:

```bash
shasum -a 256 -c PinDB-<version>-macos-arm64.pkg.sha256
```

4. Back up important databases and close PinDB. Confirm the artifact's application version is newer than your installed version. Install it normally, using the usual operating-system security prompts for the checksum-verified unsigned installer.
5. Reopen PinDB and test the PR changes. It uses the same application identity and data locations; do not uninstall the existing installation first.
6. Install a later test build with a greater version, or enable prerelease updates in Settings to receive the next eligible official beta. Stable-only settings continue to exclude betas. The official release is newer than every test build allocated for it. Do not install older artifacts, especially on macOS where manual PKG installation is not a guaranteed downgrade guard.

These are maintainer test builds, not official releases. CI uses read-only repository permissions, never attaches them to GitHub Releases, and the updater ignores internal test release tags. A rerun of the same workflow run uses the same version and commit but a distinct attempt-labeled artifact; do not treat a rerun as a new version.

## Current upgrade range

| Application version | Windows native | macOS native |
| --- | --- | --- |
| Published 0.5.0-beta.4 | 0.5.104 | 1.5.0 |
| 0.5.0-beta.4.test.1 | 2.0.1 | 2.0.1 |
| 0.5.0-beta.4.test.2 | 2.0.2 | 2.0.2 |
| 0.5.0-beta.4.test.999 | 2.9.99 | 2.9.99 |
| Official 0.5.0-beta.5 | 2.10.0 | 2.10.0 |
| 0.5.0-beta.5.test.1 | 2.10.1 | 2.10.1 |
| 0.5.0-beta.5.test.2 | 2.10.2 | 2.10.2 |
| 0.5.0-beta.5.test.999 | 2.19.99 | 2.19.99 |
| Official 0.5.0-beta.6 | 2.20.0 | 2.20.0 |

The native counter is independent of the application's semantic version and starts above the previously published installer versions. Windows MSI only compares its first three numeric components; the new counter uses a common safe subset for Windows and macOS. Existing package identities, Windows upgrade UUID, installation directories and downgrade protection are unchanged.

## Allocating the next official release

Keep `packaging/native-version-plan.txt` append-only. Its columns are:

```text
target|first shared Native Installer CI run number|first native counter|test slots
```

Before developing against the next release, append a row for its intended official version. Use a first run number greater than the previous row's first run and at or below the next actual shared workflow run number. Reserve a new native range starting strictly above the previous row's official counter (previous start + slots). The new official counter is start + slots. For the next release append a fresh interval above Beta 6 (2.20.0), using the next shared workflow run number. Windows and macOS installer smoke-test fixtures follow the latest allocation automatically. The range is limited to 1–10,000 test slots; an out-of-range run fails rather than wrapping. Do not reset or rename the shared CI workflow or alter an existing allocation. Rebase outdated branches before installing their artifacts; versions generated from an older plan remain below the official target of that plan.

The test prefix for beta.N, alpha.N or rc.N uses the preceding sequence plus `.test.<slot>` (e.g. beta.4.test.1 sorts below beta.5). Stable and hotfix targets use a reserved RC test prefix for the target numeric version. Gradle validates the ordering of plan rows, counter bounds, sequence bounds and historical mappings. The release coordinator accepts only the latest planned official tag. Unallocated newer versions cannot be packaged; update the plan first.

Native installer smoke tests build representative packages and exercise fresh installation, repeated upgrades and preserved user-data fixtures. Windows additionally verifies rejection of older MSI versions. macOS verifies the allocated CFBundleVersion, component package identity and the installed application version. JDK 25 jpackage may emit a component receipt version of 0 independently of CFBundleVersion; the receipt is not used as the application version. The smoke test exercises the actual installation sequence; the app updater does not offer downgrades. Real-device testing and a published release's actual update path should still be checked before release.
