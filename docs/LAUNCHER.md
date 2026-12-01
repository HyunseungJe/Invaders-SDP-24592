# Launcher

The Java 17 launcher runs independently of the game. Release distributions check the configured GitHub repository for a newer release and download the game JAR with its SHA-256 file. Older releases without JAR assets use the release ZIP. Main build ZIPs select their bundled commit without checking for releases. The game starts in a separate JVM when you press **Play**. The launcher stays open until the game closes.

The window uses the game's dark palette, pixel ship and title font. Its status area distinguishes checking, downloading, verifying and installing; downloads show the transferred size and percentage. **Play** becomes available only after a verified game is ready. Version information and **Include pre-releases** stay below the status area. Keyboard focus is visible, and Enter activates Play when it is available.

The launcher window and native packages use a blue launch-button icon; the running game uses its green player ship. The game icon is part of the game JAR, so it also applies when an existing launcher downloads a newer game. Application/Dock icon integration is used where the desktop supports it. Launcher appearance and icon changes require a new launcher package; game updates do not replace the launcher.

If an update fails but an installed game is verified, the window shows **Ready to play offline** with **Play** and **Retry update** available. Without a playable game, **Try again** retries preparation while Play stays disabled. Update and channel controls are disabled during preparation and while the game is running. Closing the game restores the controls; a failed game start or abnormal exit shows an error instead of a successful ready message.

## Interface preview

Ready and download states, rendered from the launcher components with example version numbers:

![Launcher ready to play](images/launcher/launcher-ready.png)

![Launcher downloading a game update](images/launcher/launcher-downloading.png)

The [running game window](images/launcher/game-window-icon.jpg) uses the green player ship as its icon, distinct from the launcher's blue launch button.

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

These packages are unsigned; macOS packages are not notarized. Linux packages are built on Ubuntu 22.04 and need a compatible desktop environment. Each package includes a Java 17 runtime used by both the launcher and its separate game process. A system Java installation is unnecessary. To update the launcher or its runtime, download a new native package; the existing data directory and saves are reused. The first installation needs internet access, while later starts can use the cached game offline. Native packages from a main build also follow the release channel; use the full main ZIP to play that exact commit offline.

On Windows, choose installation and game-data paths without emoji or other supplementary Unicode characters. Java 17's JAR loader can fail with `Error decoding percent encoded characters` for those paths; this also affects standalone JAR launches. Native Windows packages support Korean, Chinese and other basic-plane Unicode characters without changing the system locale.

You can instead download only `space-invaders-launcher.jar`; on its first online run it installs the latest game from GitHub Releases. With no release and no bundled/cached game, it shows an error instead of launching an incomplete installation. The default repository is `ogaji/Invaders-SDP-24592`.

The default update channel follows GitHub's latest stable release. **Include pre-releases** also considers `vMAJOR.MINOR.PATCH-rcN` tags and picks the highest version across release pages. The UI remembers this choice. Switching release channels never downgrades an installed release.

A `main-<commit SHA>` ZIP always selects its bundled game, even if another main build or a stable release is already cached. It caches that game without changing `current.properties` or `previous.properties`, preserving the release launcher's version selection and recovery history. It does not check the release channel, so opening a particular ZIP lets you verify that exact commit online or offline. An invalid main bundle reports an error instead of silently selecting another build. A launcher without its bundled game uses the normal release channel; other development bundles can bootstrap offline and then move to a published release.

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

Records, achievements, and Java Preferences retain the game's existing per-user locations. The launcher does not delete or replace them. Existing scores/purchases from direct `bin/space-invaders` launches are not imported automatically: with both applications closed, copy `scores` and `player_assets.properties` from the old `lib/` folder into the launcher's `saves/` folder if needed. Keep a copy of the originals.

The download is staged in the installation folder, size-limited, and checked against its SHA-256 file. Direct JARs are preferred. ZIP fallback is allowed only when a release has neither a game JAR nor its checksum; an incomplete JAR asset pair or a failed JAR download is an update failure. Legacy ZIPs are inspected for the expected executable game JAR, and archive paths are never extracted into user directories. The game JAR is validated and copied into a version directory before an atomic pointer change activates it. The installation must be on a filesystem supporting atomic file moves. A failed release download, missing asset, invalid checksum, or invalid game archive keeps the previous installation available. A damaged cache file can be replaced atomically from a verified bundle or download, including when no previous version exists. Recovery keeps the same data directory and saves. Release startup can also fall back to the previous installed version. An installation lock prevents two launchers from using the same folder simultaneously.

Checksums detect incomplete or changed downloads; they are not an independent signature if the release account itself is compromised. Only the designated release maintainers should publish assets. HTTPS is required for production downloads.

Game updates do not overwrite the running launcher or bundled runtime. Download a new launcher JAR, full ZIP, or native package and reopen it to update them. Release updates only install higher numbered versions, so publish a new version rather than replacing assets under an existing tag.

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

## Verification

Run `:launcher:test` for local HTTP fixture tests covering direct JAR preference, legacy ZIP fallback, installation, newer versions, stable/RC selection, pagination, no downgrade, main bundle selection, offline bootstrap, checksums, truncation, invalid archives, path traversal, cache recovery with and without a previous version, locking, Unicode/spaced paths, and real child-JVM execution. Subprocess tests also run the packaged standalone launcher without an external library folder and verify CLI failure messages, exit codes, and lock release. CI runs these checks on Windows, Linux, and macOS with Java 17, then extracts the actual game ZIP and boots the platform's launch script with `--offline --check-only`.

Run `:launcher:nativeSmokeTest` with JDK 17 to build and extract the host's native package into a path containing spaces, Korean, Chinese and Hebrew characters. It verifies its checksum, starts the packaged executable with system Java removed from `PATH` and `JAVA_HOME`, passes an absolute Unicode data path, checks first-install errors and a real game JAR, then runs a fixture game in the bundled child JVM. The fixture checks fonts, image and audio encoding, TLS and EC providers, working directories, saved files, and lock release. Native CI runs this test for each package target. The real game still needs the manual play/sound/persistence checks described in [Releasing](RELEASING.md).
