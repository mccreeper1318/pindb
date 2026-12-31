# Release process

From 0.5.0 Beta 5, official release packages target Windows 11 x64 and macOS Apple Silicon ARM64. Intel Mac and Linux packages from earlier tags remain available; their original release workflows are historical.

## Release checklist

1. Merge the intended prerelease changes to `dev` for betas. Merge the intended stable release changes to `main` for stable releases.
2. Confirm Windows x64, macOS ARM64 and Linux-hosted Java/JavaFX regression CI are green. Ensure the upcoming official version is the latest target in `packaging/native-version-plan.txt`; see [CI test installers](ci-test-installers.md) for how to append a new allocation.
3. Before a stable release, complete the milestone's website release-readiness checklist on `gh-pages`.
4. Create and push the intended release tag from the release commit (`dev` for betas, `main` for stable releases). Use its exact tag as the workflow ref if manually dispatching or recovering a release; never build historical tags with newer release workflows.
5. The release coordinator creates or validates a draft, classifies the tag as stable or prerelease, and dispatches Windows and Apple Silicon macOS package builds.
6. Each native build verifies the installer and generates its package-specific SHA-256 checksum.
7. The coordinator waits for both builds to succeed and checks the exact expected asset names and all checksums before publishing the draft.
8. Add the matching consolidated changelog notes to the release description; verify published download links and test installation and in-application updates on both supported platforms before broadly announcing the release.

The Gradle application version is supplied from the normalized release tag.

## Expected release assets

A complete release contains exactly four native package/checksum assets:

```text
PinDB-<version>-windows-x64.exe
PinDB-<version>-windows-x64.exe.sha256
PinDB-<version>-macos-arm64.pkg
PinDB-<version>-macos-arm64.pkg.sha256
```

GitHub-generated source archives are additional downloads and not counted. The historical package assets are not deleted.

## Native package versions

Installer filenames and the application display use the normalized application version. From 0.5.0 Beta 5 onward, both official installers use the monotonic native counter reserved in `packaging/native-version-plan.txt`. Native metadata for historical tags is unchanged. Allocate each official release before pushing its tag. Test builds automatically advance from the highest published tag and the last uploaded test. See [CI test installers](ci-test-installers.md) and [update-system.md](update-system.md).

## macOS release automation

The macOS release workflow runs on `macos-15` (Apple Silicon / ARM64). The build job:

1. Checks out the exact `refs/tags/<release-tag>` ref rather than a similarly named branch.
2. Uses Java 25.
3. Verifies the runner architecture.
4. Runs the test suite and `packageMacPkg`.
5. Runs `packaging/macos/verify-package.sh` to verify package architecture, launcher/runtime architecture, bundle/package metadata, icon metadata, and `.pindb` association.
6. Generates and verifies the package-specific SHA-256 file.
7. Uploads the PKG/checksum pair as a workflow artifact.

The final publishing job receives release-write permission only after the native build succeeds. Build jobs themselves use read-only repository access and do not retain checkout credentials.

When rebuilding an existing release, the macOS publisher performs a staged transactional swap instead of destructively using `--clobber`:

- both replacement Mac assets are uploaded under non-canonical temporary names;
- GitHub-side digest and size are verified before existing canonical assets are touched;
- old assets are retained as temporary backups;
- checksum assets are promoted before their matching packages so clients do not see a package without a checksum;
- the new canonical set is verified before backups are removed;
- failures, interruptions, and termination signals trigger rollback logic;
- same-tag macOS release runs are serialized to avoid concurrent replacement of the same assets.

Temporary/backup Mac asset names intentionally do not match the updater's canonical `-macos-arm64.pkg` suffixes, so the application ignores them during a replacement transaction.

## macOS signing and notarization status

PinDB macOS PKGs are currently **unsigned and not notarized**. This is an intentional current limitation, not a build failure.

Release notes and the website must make this limitation visible before download. Users should be told to:

1. download the PKG and matching `.sha256` only from the official PinDB GitHub Release;
2. verify the SHA-256 digest;
3. open only that verified package;
4. approve it using the normal macOS security/Installer controls if Gatekeeper warns about the unidentified developer;
5. never disable Gatekeeper globally as part of PinDB installation guidance.

## Release acceptance

Before a stable release is considered ready:

- all supported native CI jobs and Linux-hosted regression checks must be green;
- the website review and any necessary updates must be completed before publication;
- the Apple Silicon manual acceptance checklist and Windows install/update checks must pass;
- remaining platform-specific limitations must be documented in the release notes, README and website.

After publication, verify the two published installers, both checksums, and the website download links. Historical packages remain available but are no longer supported.
