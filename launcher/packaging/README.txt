SPACE INVADERS LAUNCHER

This package includes Java. No system Java installation is required.

Windows 10 version 1903 or later / Windows 11: extract the ZIP and open InvadersLauncher.exe.
On Windows, avoid emoji in the installation and game-data paths because of a
Java 17 JAR-loading limitation. Korean, Chinese and other basic-plane characters work.
macOS: open the DMG and copy InvadersLauncher.app to Applications.
Linux: extract the tar.gz and run InvadersLauncher/bin/InvadersLauncher.

Connect to the internet on the first run to install the game from GitHub Releases.
Enable Include pre-releases to install a release candidate when no stable release
is available. Later runs can play an installed game offline.

Game and compatible launcher JAR updates are installed automatically and preserve
saved progress. Failed launcher updates use a verified cached or bundled version.
Older installations need a one-time upgrade to a bootstrap-enabled package.
Bootstrap, native executable and bundled Java changes still require downloading
a new package. Keep the same game-data directory to reuse saves and settings.

The full game ZIP remains available for offline installation with Java 17+.
The runtime's legal directory contains its license notices.

CLI options: --help, --offline, --check-only, --play, --include-prereleases,
--data-dir PATH and --repository OWNER/REPO. On Windows, use the additional
InvadersLauncher-console.exe for terminal output.
