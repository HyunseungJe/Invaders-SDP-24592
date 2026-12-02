# Releasing the game

The [CI workflow](../.github/workflows/ci.yml) checks every pull request and `main` push on Windows, Linux, and macOS with Java 17, including launcher update and process tests. It also builds and tests native packages on Windows x64, Linux x64, macOS Apple Silicon, and macOS Intel. After every check passes on `main`, it uploads the complete set of distributable files as a seven-day Actions artifact. The [release workflow](../.github/workflows/release.yml) publishes one GitHub Release when a `vMAJOR.MINOR.PATCH` or `vMAJOR.MINOR.PATCH-rcN` tag is pushed. The tag must point to a commit in `main`. Publishing waits for all platform checks and native package tests, then verifies every required file and checksum before uploading anything.

Each release contains these seven assets, a `.sha256` checksum for each, and automatically generated release notes:

| Asset | Contents |
| --- | --- |
| `space-invaders-VERSION.zip` | Game, standalone launcher, and cross-platform launch scripts; requires Java 17 or later and supports first-run offline play |
| `space-invaders-VERSION.jar` | Self-contained game JAR for direct launcher updates or `java -jar` |
| `space-invaders-launcher.jar` | Standalone launcher; requires Java 17 or later |
| `space-invaders-launcher-VERSION-windows-x64.zip` | Windows executables and Java 17 runtime |
| `space-invaders-launcher-VERSION-linux-x64.tar.gz` | Linux executable and Java 17 runtime |
| `space-invaders-launcher-VERSION-macos-arm64.dmg` | Apple Silicon application and Java 17 runtime |
| `space-invaders-launcher-VERSION-macos-x64.dmg` | Intel Mac application and Java 17 runtime |

Native packages contain the bootstrap, launcher and runtime; they install the game on their first online run. They are unsigned, and macOS applications are not notarized. Bootstrap-enabled packages update compatible launcher JARs and game JARs separately. Existing installations need a one-time manual upgrade; later bootstrap, native-wrapper or runtime changes still require a new package. Keep the full ZIP and its checksum for existing launchers and offline installation.

The launcher asset retains the name `space-invaders-launcher.jar`. Its manifest must declare the release version without `v`, `Main-Class: launcher.Bootstrap`, `Launcher-Protocol: 1` and `Launcher-Java: 17`. The release asset verifier checks these fields as well as every checksum. Keep the protocol-1 entry point and startup handshake compatible when publishing launcher updates; an incompatible protocol requires new bootstrap packages and migration instructions.

## Before the first release

The [README](../README.md#attribution-and-licensing) records the maintainer's confirmation of redistribution permission. Release tags are managed by the Dev Lead (`HyunseungJe`) and repository owner (`ogaji`). The active `v*` tag ruleset restricts creation, updates, and deletion to these accounts. Published version tags must not be moved or reused, including by these maintainers.

## Create a release

After the release changes have passed review and merged into `main`, verify packaging changes with a pre-release first. Tag the current remote `main` commit using an unused version:

```bash
git fetch origin main
git tag -a v0.3.0-rc1 origin/main -m "Release v0.3.0-rc1"
git push origin v0.3.0-rc1
```

Replace `v0.3.0-rc1` with the intended unused version. The tag push triggers the workflow. It checks the tagged commit, builds common and native assets, and publishes an `-rcN` tag as a GitHub pre-release. Stable version tags publish regular releases. Do not move or reuse a published version tag.

To check a downloaded asset, place its `.sha256` file beside it. On Linux:

```bash
sha256sum -c space-invaders-0.3.0-rc1.zip.sha256
```

On macOS use `shasum -a 256 -c space-invaders-0.3.0-rc1.zip.sha256`. On Windows compare `Get-FileHash -Algorithm SHA256` with the downloaded checksum. The workflow uses `launcher/packaging/verify-assets.sh VERSION DIRECTORY` to require all seven files and verify their checksums before publishing.

For the first pre-release, download each native package onto its target OS and architecture. Test on a desktop without system Java: open the launcher, enable **Include pre-releases**, and press **Play**. Play one level with sound, then restart and confirm that records and purchases persist. Repeat with the network unavailable after installation. Also extract the full ZIP on a machine with Java 17, start `Launch.bat` or `sh launch.sh`, and verify offline first-run play. Record which OS/architecture combinations were tested in the release PR or Jira issue. Automated native smoke tests check process startup, runtime providers, and save preservation; they do not replace these interactive game checks.

To verify a later update, keep an older bootstrap-enabled launcher package and its data directory, publish the next version, and reopen that original package. It should select the newer launcher payload after its startup handshake, update the game JAR, preserve progress and leave the original package and runtime unchanged. Reopen again to verify that the launcher payload is reused. Repeat offline and with a deliberately failed update in an isolated test repository to verify that the cached launcher and game remain usable. Record launcher and game versions separately, along with the tested OS/architecture. Existing pre-bootstrap launchers should still receive game updates through their original contract.

Test an interrupted launcher download, checksum mismatch and a launcher that cannot start; each must preserve or restore a working launcher without a restart loop. Native smoke tests cover cache and process recovery, while local HTTP regressions cover download failures. Before a stable release, record interactive launch/close and saved-progress checks with the actual packages. New launchers prefer the game JAR pair; they use a legacy ZIP only if neither direct game JAR asset exists. A missing checksum, invalid game JAR, or failed download must keep the last playable installation rather than retrying the ZIP. Keep the game self-contained: additional runtime JARs require a new launcher/package contract. See [Launcher](LAUNCHER.md).
