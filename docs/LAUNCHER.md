# Launcher

The Java 17 launcher runs independently of the game. A bootstrap checks for a compatible launcher update before opening the launcher UI. The launcher then checks the configured GitHub repository for a newer game and downloads its JAR with the SHA-256 file. Older releases without game JAR assets use the release ZIP. Main build ZIPs run their bundled launcher and game without checking for releases. The game starts in a separate JVM when you press **Play**. The launcher stays open until the game closes.

The window uses the game's dark palette, pixel ship and title font. Its status area distinguishes checking, downloading, verifying and installing; downloads show the transferred size and percentage. **Play** becomes available only after a verified game is ready. Version information and **Include pre-releases** stay below the status area. Keyboard focus is visible, and Enter activates Play when it is available.

The launcher window and native packages use a blue launch-button icon; the running game uses its green player ship. The game icon is part of the game JAR, so it also applies when an existing launcher downloads a newer game. Application/Dock icon integration is used where the desktop supports it. Bootstrap-enabled installations receive launcher UI and window-icon changes automatically. Icons embedded in the native executable or application bundle still require a new package.

If an update fails but an installed game is verified, the window shows **Ready to play offline** with **Play** and **Retry update** available. Without a playable game, **Try again** retries preparation while Play stays disabled. Update and channel controls are disabled during preparation and while the game is running. Closing the game restores the controls; a failed game start or abnormal exit shows an error instead of a successful ready message.

## Interface preview

Ready and download states, rendered from the launcher components with example version numbers:

![Launcher ready to play](images/launcher/launcher-ready.png)

![Launcher downloading a game update](images/launcher/launcher-downloading.png)

The [running game window](images/launcher/game-window-icon.jpg) uses the green player ship as its icon, distinct from the launcher's blue launch button.

## Upgrading to v0.4.0-rc1

If you already use an older launcher, replace it once to install the new bootstrap. The old launcher can update the game, but it cannot install the bootstrap itself.

1. Close the game and launcher. Open the [v0.4.0-rc1 release](https://github.com/ogaji/Invaders-SDP-24592/releases/tag/v0.4.0-rc1) and download the launcher package for your platform from **Assets**. Use `windows-x64.zip` for 64-bit Windows, `macos-arm64.dmg` for Apple Silicon, `macos-x64.dmg` for Intel Macs, or `linux-x64.tar.gz` for 64-bit Linux. Install or extract the package as described under [Installation](#installation).
2. Start the new launcher with the same GitHub repository and data directory so it can reuse your saves and settings.
3. Enable **Include pre-releases**. When the game is ready, confirm that the launcher shows game version `0.4.0-rc1` before pressing **Play**.

### RC playtest

- Check that the game launches and exits, background music and sound effects play, and item slots work. Use movement and fire keys that do not conflict with `Q` or `E`.
- Restart the game and verify that your Credits and purchases are still there.
- After the first successful online installation, close the game and launcher, disconnect from the internet, and verify that you can launch the cached game.

Share your OS and architecture, tested version, results, and any issue links or screenshots with the team. Include your expected finish time if testing is still in progress.

## Installation

Download and extract `space-invaders-VERSION.zip`. It includes a playable game even before the first online update:

| Platform | Start |
| --- | --- |
| Windows | Double-click `Launch.bat` |
| macOS | Open `Launch.command`, or run `sh launch.sh` |
| Linux | Run `sh launch.sh` |
| Any supported platform | `java -jar space-invaders-launcher.jar` |

Java 17 or newer is required for this full ZIP. Run the Java command from the extracted folder. The scripts switch to that folder before launching, which also avoids Java 17's Windows command-line limitation for some non-ASCII absolute paths. Relative `--data-dir` paths supplied to a script are resolved from the extracted folder. If macOS blocks a downloaded command script, use `sh launch.sh` from Terminal.

Native launcher packages include Java and install the game on their first online run:

| Platform | Asset | Start |
| --- | --- | --- |
| Windows 10 1903+ / Windows 11 x64 | `space-invaders-launcher-VERSION-windows-x64.zip` | Extract, then open `InvadersLauncher/InvadersLauncher.exe` |
| macOS Apple Silicon | `space-invaders-launcher-VERSION-macos-arm64.dmg` | Copy `InvadersLauncher.app` to Applications, then open it |
| macOS Intel | `space-invaders-launcher-VERSION-macos-x64.dmg` | Copy `InvadersLauncher.app` to Applications, then open it |
| Linux x64 | `space-invaders-launcher-VERSION-linux-x64.tar.gz` | Extract with `tar -xzf`, then run `InvadersLauncher/bin/InvadersLauncher` |

These packages are unsigned; macOS packages are not notarized. Linux packages are built on Ubuntu 22.04 and need a compatible desktop environment. Each package includes a Java 17 runtime used by the bootstrap, launcher and separate game process. A system Java installation is unnecessary. Launcher JAR updates are automatic; bootstrap, native executable and runtime changes require a new package. The existing data directory and saves are reused. The first installation needs internet access, while later starts can use the cached game offline. Native packages from a main build also follow the release channel; use the full main ZIP to play that exact commit offline.

On Windows, choose installation and game-data paths without emoji or other supplementary Unicode characters. Java 17's JAR loader can fail with `Error decoding percent encoded characters` for those paths; this also affects standalone JAR launches. Native Windows packages support Korean, Chinese and other basic-plane Unicode characters without changing the system locale.

You can instead download only `space-invaders-launcher.jar`; on its first online run it installs the latest game from GitHub Releases. With no release and no bundled/cached game, it shows an error instead of launching an incomplete installation. The default repository is `ogaji/Invaders-SDP-24592`.

The default update channel follows GitHub's latest stable release. **Include pre-releases** also considers `vMAJOR.MINOR.PATCH-rcN` tags and picks the highest version across release pages. The UI remembers this choice. Switching release channels never downgrades an installed release.

A `main-<commit SHA>` ZIP always selects its bundled game, even if another main build or a stable release is already cached. It caches that game without changing `current.properties` or `previous.properties`, preserving the release launcher's version selection and recovery history. It does not check the release channel, so opening a particular ZIP lets you verify that exact commit online or offline. An invalid main bundle reports an error instead of silently selecting another build. A launcher without its bundled game uses the normal release channel; other development bundles can bootstrap offline and then move to a published release.

## Launcher self-updates

Existing installations such as v0.3.0 need a **one-time manual upgrade** to a bootstrap-enabled launcher JAR, full ZIP or native package. Close the launcher and game, install the newer package, then open it with the same repository and data directory. Saves and settings are reused. Subsequent compatible launcher releases are downloaded automatically on startup; there is no need to replace the installed package for each UI or launcher fix.

The installed JAR starts `launcher.Bootstrap`. It selects the newer of the verified cached launcher and its bundled payload, then checks the selected GitHub release channel. A download must match the published checksum and bootstrap compatibility contract. The bootstrap starts the payload's `launcher.Launcher` directly in another JVM, avoiding recursive self-update checks. Original options and the original game bundle location are passed through a temporary properties file, preserving Unicode paths when the child working directory changes.

The active launcher record changes only after a startup handshake: the window has opened, or CLI initialization has reached the game-update stage. A normal game/update error keeps its original exit code and does not roll back working launcher code. A payload that exits or fails to acknowledge startup within 30 seconds is stopped and quarantined by checksum; a verified previous or bundled launcher is tried. Each payload is tried at most once per startup. A quarantined download is not fetched again unless the published checksum changes. If all verified launchers fail, reinstall a newer package; the bootstrap does not remove saved progress.

Offline startup and failed update checks use verified cached or bundled code. `--offline` disables both launcher and game network access. The window's saved **Include pre-releases** preference is used on the next startup; CLI selection remains explicit. A full main ZIP bypasses launcher self-updates as well as game release checks, preserving both sets of release records. Bootstrap, native wrappers, bundled Java and code-signing changes still require manual package replacement.

Missing, unreadable or malformed preferences use the stable channel by default without quarantining working launcher code. `--include-prereleases` still selects pre-releases explicitly. Corrected preferences are read on the next startup.

## Updates and saved progress

The launcher keeps its installation in the following per-user location, with a repository-specific subfolder:

| Platform | Base folder |
| --- | --- |
| Windows | `%LOCALAPPDATA%/SpaceInvaders/` |
| macOS | `~/Library/Application Support/SpaceInvaders/` |
| Linux | `$XDG_DATA_HOME/space-invaders/`, or `~/.local/share/space-invaders/` |

The default repository subfolder is `ogaji-invaders-sdp-24592`. It contains:

- `versions/<version>/<sha256>.jar`: verified game files; intact cached files are reused.
- `current.properties` and `previous.properties`: active and previous versions for the release launcher; main ZIPs leave both records unchanged.
- `saves/`: high scores, purchases, and game working files; passed to the game through `invaders.storageDir`.
- `game.log`: output from the game process.
- `launcher/versions/<version>/<sha256>.jar`: immutable launcher payloads.
- `launcher/current.properties` and `launcher/previous.properties`: launcher selection and recovery records.
- `launcher/rejected/`: checksums of payloads that failed their startup handshake.
- `launcher/launcher.log`: output from the launcher UI process. CLI output remains in the terminal.

Records, achievements, and Java Preferences retain the game's existing per-user locations. The launcher does not delete or replace them. Existing scores/purchases from direct `bin/space-invaders` launches are not imported automatically: with both applications closed, copy `scores` and `player_assets.properties` from the old `lib/` folder into the launcher's `saves/` folder if needed. Keep a copy of the originals.

The download is staged in the installation folder, size-limited, and checked against its SHA-256 file. Direct JARs are preferred. ZIP fallback is allowed only when a release has neither a game JAR nor its checksum; an incomplete JAR asset pair or a failed JAR download is an update failure. Legacy ZIPs are inspected for the expected executable game JAR, and archive paths are never extracted into user directories. The game JAR is validated and copied into a version directory before an atomic pointer change activates it. The installation must be on a filesystem supporting atomic file moves. A failed release download, missing asset, invalid checksum, or invalid game archive keeps the previous installation available. A damaged cache file can be replaced atomically from a verified bundle or download, including when no previous version exists. Recovery keeps the same data directory and saves. Release startup can also fall back to the previous installed version. An installation lock prevents two launchers from using the same folder simultaneously.

Checksums detect incomplete or changed downloads; they are not an independent signature if the release account itself is compromised. Only the designated release maintainers should publish assets. HTTPS is required for production downloads.

Game and launcher updates use separate version directories and never overwrite the installed application package. The bootstrap holds `launcher/bootstrap.lock` for the payload's lifetime, and the launcher retains the existing game installation lock while it and the game run. Release updates only install higher numbered versions, so publish a new version rather than replacing assets under an existing tag. Recovery can select an older verified version when newer code is damaged or cannot start.

## Command-line use

```sh
java -jar space-invaders-launcher.jar --help
java -jar space-invaders-launcher.jar --include-prereleases
java -jar space-invaders-launcher.jar --offline
java -jar space-invaders-launcher.jar --check-only --data-dir "/path/to/game data"
java -jar space-invaders-launcher.jar --play
java -jar space-invaders-launcher.jar --repository OWNER/REPO
```

`--check-only` prints the update result without opening a window or launching a game. Exit code zero means a playable installation is available, including an offline fallback; warnings explain unsuccessful update checks. `--play` checks for updates, runs the game, waits for it to close, and returns its exit code. `--offline` skips network access. CLI pre-release selection is explicit; only the UI persists the checkbox preference. A custom repository uses its own cache and never imports the default repository's bundled game.

Native launchers accept the same arguments. On Windows use `InvadersLauncher-console.exe` for terminal output. On macOS use `InvadersLauncher.app/Contents/MacOS/InvadersLauncher`; on Linux use `InvadersLauncher/bin/InvadersLauncher`.

## Release contract

For tag `v1.2.3`, publish `space-invaders-1.2.3.jar` and `space-invaders-1.2.3.jar.sha256`. The checksum file uses `sha256sum` format and names that exact JAR. The JAR must have `Main-Class: engine.Core` and contain all game resources and dependencies. Duplicate matching assets or an incomplete JAR/checksum pair are rejected.

Also retain `space-invaders-1.2.3.zip` and its checksum for older launchers and offline installation. The game must be at `space-invaders-1.2.3/lib/space-invaders-1.2.3.jar`. Other JARs under `lib/` are rejected to avoid launching an incomplete classpath. The release workflow produces the JAR, full ZIP, standalone launcher JAR, and four native packages with a checksum for each. See [Releasing](RELEASING.md) for the complete asset list.

For launcher updates, publish `space-invaders-launcher.jar` and `space-invaders-launcher.jar.sha256`. The JAR is self-contained and its manifest must contain `Main-Class: launcher.Bootstrap`, `Implementation-Version: 1.2.3` matching the tag without `v`, `Launcher-Protocol: 1` and `Launcher-Java: 17`. Protocol 1 uses the `launcher.Launcher` entry point and `StartupContext` handshake. The bootstrap accepts at most a 16 MiB launcher JAR and 64 MiB of expanded entries. Missing, duplicate, incompatible or incorrectly versioned assets retain the existing launcher. Older releases without launcher assets are skipped. The asset verification script checks this manifest contract before publishing.

## Verification

Run `:launcher:test` for local HTTP fixture tests covering direct JAR preference, legacy ZIP fallback, installation, newer versions, stable/RC selection, pagination, no downgrade, main bundle selection, offline bootstrap, checksums, truncation, invalid archives, path traversal, cache recovery with and without a previous version, locking, Unicode/spaced paths, and real child-JVM execution. Subprocess tests also run the packaged standalone launcher without an external library folder and verify CLI failure messages, exit codes, and lock release. CI runs these checks on Windows, Linux, and macOS with Java 17, then extracts the actual game ZIP and boots the platform's launch script with `--offline --check-only`.

Bootstrap regressions use a local release server and actual child JVMs to cover successful updates, download reuse, startup failure and timeout recovery, quarantine, incompatible metadata, cache repair, stable/RC selection, Unicode argument forwarding, exit codes and both installation locks. They also check an updated real launcher with the original game bundle and a full main ZIP with existing release records.

Run `:launcher:nativeSmokeTest` with JDK 17 to build and extract the host's native package into a path containing spaces, Korean, Chinese and Hebrew characters. It verifies its checksum, starts the packaged executable with system Java removed from `PATH` and `JAVA_HOME`, passes an absolute Unicode data path, checks first-install errors and a real game JAR, then runs a fixture game in the bundled child JVM. The fixture checks fonts, image and audio encoding, TLS and EC providers, working directories, saved files, and lock release. Native CI runs this test for each package target. The real game still needs the manual play/sound/persistence checks described in [Releasing](RELEASING.md).

Native smoke tests also start a newer cached launcher, recover from a payload with broken startup bytecode, and restore the bundled launcher after cache corruption. They verify that the installed package and saved files remain unchanged.
