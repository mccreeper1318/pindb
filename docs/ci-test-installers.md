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

These are maintainer test builds. CI uses read-only repository permissions and never attaches them to GitHub Releases. The updater ignores internal test tags.

## How the next installer is chosen

Native Installer CI reads all published releases, including prereleases, and uses the highest PinDB version. It reads the installer plan from that exact tag. Drafts and test tags do not advance the baseline. No branch edit is needed to start testing after publication.

The first test uses the published native counter plus one. Each subsequent test increments the highest previous test by one across PRs, branches and platforms. CI checks installer artifacts and successful upload steps in Actions history so an expired ZIP or a failed second platform cannot reset the sequence. Preserve the workflow history until the next official release. A run with no uploads consumes no number. Use **Re-run all jobs** to refresh the allocation on retries.

The shared queue covers allocation through upload on both platforms and official publication. Each platform receives the same temporary plan. Its final row is a fixture for testing upgrades to a future official build. It does not authorize a release or require a specific next tag.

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
| 0.5.0-beta.6.test.1 | 2.20.1 | 2.20.1 |
| 0.5.0-beta.6.test.2 | 2.20.2 | 2.20.2 |

The native counter is independent of the application's semantic version and starts above the previously published installer versions. Windows MSI only compares its first three numeric components; the new counter uses a common safe subset for Windows and macOS. Existing package identities, Windows upgrade UUID, installation directories and downgrade protection are unchanged.

## Allocating the next official release

The checked-in `packaging/native-version-plan.txt` still controls official tags. Append a row before releasing the next official version. Preserve all historical rows. The fields are the new tag, an increasing allocation ID (formerly the first workflow run), the preceding official native counter plus one, and the reserved test slots. Use 999 slots. The next official counter is the new start plus the slot count. CI rejects exhausted ranges and incomplete release metadata instead of issuing a duplicate.

For example, after Beta 6 the next allocation starts at 22001, and 999 test slots leave 23000 for the next official installer. The next official tag might be another beta, an RC or stable. Tests remain `0.5.0-beta.6.test.N` until that tag is published. After an RC they follow the same rule, such as `0.5.0-rc.1.test.N`. After stable, the test uses the next hotfix number with `-alpha.0.test.N`, so it sorts above stable and below the next official hotfix or feature release.

Native installer smoke tests build representative packages and exercise fresh installation, repeated upgrades and preserved user-data fixtures. Windows additionally verifies rejection of older MSI versions. macOS verifies the allocated CFBundleVersion, component package identity and the installed application version. JDK 25 jpackage may emit a component receipt version of 0 independently of CFBundleVersion; the receipt is not used as the application version. The smoke test exercises the actual installation sequence; the app updater does not offer downgrades. Real-device testing and a published release's actual update path should still be checked before release.
