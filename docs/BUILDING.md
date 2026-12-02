# Building and testing

Use **JDK 17, 21, or 25**, available through `JAVA_HOME` or `PATH`. Compilation, tests, and game launch use the JDK running Gradle; a separate JDK 17 installation is not required. The build targets Java 17 with `--release 17` and uses the included **Gradle 9.8.2 Wrapper**. Gradle, JUnit, JaCoCo, and Spotless are downloaded automatically; the first build needs internet access. No separate Gradle installation or IDE plugin is required.

## Build and run

From the repository root, run:

```powershell
# Windows PowerShell
.\gradlew.bat clean build
.\gradlew.bat run
```

```bash
# macOS / Linux
sh ./gradlew clean build
sh ./gradlew run
```

`build` compiles the game, runs the checks below, and creates the JAR and distributions under `build/`. Use `run` to open the game for manual testing.

## IntelliJ IDEA

1. Open the repository folder containing `settings.gradle` as a Gradle project.
2. Set **Project SDK** and **Gradle JVM** to the same JDK (17, 21, or 25), keeping the project language level at **17**. In **Settings → Build, Execution, Deployment → Build Tools → Gradle**, use the **Wrapper** and select **Gradle** for building and running tests.
3. Reload the Gradle project, then select **Invaders - Run** from the run configuration menu. The shared configurations in `.run/` use the same tasks as the command line.

Gradle configures `src/`, `res/`, and `test/`; manual source-root or classpath setup is unnecessary. If the shared configurations are not visible yet, run the corresponding task from the Gradle tool window after reloading.

## Tasks and reports

Run a task with `.\gradlew.bat <task>` on Windows or `sh ./gradlew <task>` on macOS/Linux.

| Task | IntelliJ configuration | Purpose |
| --- | --- | --- |
| `run` | Invaders - Run | Compile and launch the game |
| `build` | Invaders - Build | Compile, run `check`, and package the game |
| `check` | Invaders - Check | Run JUnit, standalone regression tests, Spotless, and combined coverage |
| `test` | Invaders - JUnit Tests | Run JUnit 5 tests |
| `smokeTest` | Invaders - Regression Tests | Run registered `main()` regression tests |
| `jacocoTestReport` | Invaders - Coverage | Run both test groups and generate JaCoCo reports |
| `spotlessCheck` | Invaders - Format Check | Check whitespace without changing files |
| `spotlessApply` | Invaders - Format | Apply whitespace cleanup |
| `releaseAssets` | — | Stage the full ZIP, game JAR, launcher JAR, and checksums in `build/release/common/` |
| `:launcher:test` | — | Run bootstrap self-update, game installation, and child-process regression tests |
| `:launcher:nativePackage` | — | Build a native launcher with the host's Java 17 runtime |
| `:launcher:nativeSmokeTest` | — | Build, extract, and test the host's native package without system Java |

- JUnit results: `build/reports/tests/test/index.html`.
- Combined JaCoCo coverage: `build/reports/jacoco/test/html/index.html` and `build/reports/jacoco/test/jacocoTestReport.xml`.
- Standalone regression results appear in the console and contribute to the combined coverage report.

Spotless currently handles trailing whitespace, final newlines, and LF line endings. It converts leading Java tabs to four spaces and preserves import order. A broader Java formatting style remains open for course-wide discussion. Coverage is reported without enforcing a minimum percentage.

Test sources from `test/` and `tests/` are consolidated under `test/`, following their Java package directories. The build rejects Java files left under `tests/` so they cannot be silently skipped. JUnit 5 tests are discovered automatically. Standalone `main()` suites are listed in `smokeTestClasses` in `build.gradle`; register new standalone `*Test.java` suites there so `check` runs them. `test/shop/ShopPreview.java` is a manual tool outside the automated checks.

To run one suite, use `test --tests "engine.FileManagerTest"` for JUnit or `smokeLevelModelTest` for a standalone test. Use `tasks` to list all available tasks. Use these Gradle tasks instead of manual `javac` commands in older team documents.

The root JUnit and standalone regression tasks set `INVADERS_TEST_NO_AUDIO=true` in their test processes. Child game JVMs inherit this setting, so automated gameplay checks do not open an audio output device or play sound. Audio asset tests still load and convert every WAV and collect playback samples without a device. The `run` task and packaged game do not set this variable; use a normal game launch to check audible BGM/SFX. If running tests directly outside Gradle, set the variable only for that test process, not globally.

## CI and local files

[GitHub Actions](../.github/workflows/ci.yml) runs `clean check` with JDK 17 on Windows, Linux, and macOS for pull requests and pushes to `main`. These jobs verify the minimum supported Java version, including the independent launcher; JDK 21 and 25 are checked separately when changing JDK support or build tooling. A reusable [native packaging workflow](../.github/workflows/package-native.yml) then builds and tests Windows x64, Linux x64, macOS Apple Silicon, and macOS Intel packages. Available test, coverage, and native process logs are kept as workflow artifacts for seven days, including on failed builds. After all checks and native package tests pass on `main`, a final job assembles all seven distributable files and their checksums into one artifact.

`clean` removes generated files under `build/`. Gradle `run` keeps local scores and player assets in the repository root; records and achievements use the existing `.space-invaders/` directory under the user's home. Build output, local saves, and personal IDE settings are excluded from Git.

## Download and run a build

For the latest `main` build, open the successful **Java 17 Gradle build** run on the repository's **Actions** page and download the `main-<commit SHA>` artifact. It contains the full `space-invaders-main-<short SHA>.zip`, game JAR, standalone launcher JAR, and four native packages, each with a checksum, and is available for seven days. Pull request runs build and test packages without uploading distributable assets. Tagged builds are available on the repository's **Releases** page.

Extract the game ZIP and run `Launch.bat` on Windows, `Launch.command` on macOS, or `sh launch.sh` on Linux/macOS. Java 17 or later must be installed. Release ZIPs check GitHub Releases for compatible launcher updates, then update the game JAR before you press **Play**. A main ZIP always uses its bundled launcher and game without checking for releases, even when another build is already cached. `java -jar space-invaders-launcher.jar` also works on all three platforms. The existing `bin/space-invaders` scripts run the bundled game directly without updating.

Native packages include Java and install the game on their first online run. Their game version follows the release channel, including when the package comes from a main build. Use the full main ZIP to verify that particular commit. See [Launcher](LAUNCHER.md) for native startup paths and package limitations.

Build the ZIP with `distZip -PreleaseVersion=0.3.0-rc1`, or stage all common assets with `releaseAssets -PreleaseVersion=0.3.0-rc1`. Build just the independent executable launcher JAR with `:launcher:jar`, and run its update/install regression tests with `:launcher:test`. Launcher tests are also part of root `check`. Its JUnit report is `launcher/build/reports/tests/test/index.html`.

## Native launcher packaging

Packaging requires **JDK 17** with `jlink` and `jpackage`, running on the target operating system and architecture. It cannot cross-compile another platform's package. CI uses Windows x64, Ubuntu 22.04 x64, and macOS 15 on both Apple Silicon and Intel. Linux packaging also requires `tar`; macOS uses the system disk-image tools. Windows produces a portable ZIP and requires the Windows SDK's `mt.exe`, available on the CI runner; WiX is unnecessary. The build finds `mt.exe` on `PATH` or under the default Windows Kits installation. Set `MT_EXE` to its full path for a custom SDK location.

```powershell
.\gradlew.bat :launcher:nativeSmokeTest -PreleaseVersion=0.3.0-rc1
```

```bash
sh ./gradlew :launcher:nativeSmokeTest -PreleaseVersion=0.3.0-rc1
```

The host's archive and checksum are written to `launcher/build/distributions/`. Packaging sources and shared asset tasks live in `launcher/packaging/`. The runtime retains `bin/java` for the separate game JVM and includes the Java SE modules, EC provider, compatibility APIs, and locale data. Windows packaging merges a [UTF-8 process-code-page setting](https://learn.microsoft.com/en-us/windows/apps/design/globalizing/use-utf8-code-page) into both launcher executables and the bundled `java.exe`/`javaw.exe`, preserving their existing manifest settings. This supports installation and data paths outside the system code page on Windows 10 version 1903 or later without changing the system locale. Only the packaged copies are modified. Java 17's separate JAR-loader limitation for supplementary characters such as emoji still applies; see [Launcher](LAUNCHER.md).

Native package tests extract the actual archive into a path containing spaces, Korean, Chinese and Hebrew characters, remove system Java from the launched process environment, and check the executable and child JVM with an absolute Unicode data path. They also verify a newer launcher payload, startup-failure fallback and recovery from a corrupt launcher cache. Logs are under `launcher/build/native-smoke/`. Code signing, notarization, and automatic bootstrap/native-wrapper/runtime replacement remain outside this packaging workflow.

The launcher JAR's manifest starts `launcher.Bootstrap` and declares its release version, bootstrap protocol and Java compatibility. No additional release asset is needed: compatible updates use the existing launcher JAR and SHA-256 pair. The installed JAR remains the bootstrap and bundled fallback; downloaded payloads run from the per-user launcher cache. See [Launcher self-updates](LAUNCHER.md#launcher-self-updates) for the protocol and one-time migration.

Native package metadata uses the numeric release version without its RC suffix; non-release builds use `1.0.0`. macOS requires a positive major component, so its internal bundle version adds one to the release's major version (`0.3.0-rc1` becomes `1.3.0`). Archive filenames, launcher metadata, and game update comparisons retain the original version.

See [Launcher](LAUNCHER.md) for options, data directories, and the update contract.

See [Releasing the game](RELEASING.md) for version tags, release archives, and checksums.
