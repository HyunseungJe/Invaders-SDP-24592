package launcher;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import javax.swing.JOptionPane;

/** Stable entry point. Only the payload JAR is updated; the bootstrap and bundled runtime stay installed. */
public final class Bootstrap {
    private Bootstrap() { }

    public static void main(String[] args) {
        boolean console = java.util.Arrays.stream(args).anyMatch(arg ->
                arg.equals("--check-only") || arg.equals("--play") || arg.equals("--help") || arg.equals("-h"));
        try {
            Properties config = new Properties();
            try (InputStream input = Bootstrap.class.getResourceAsStream("/launcher.properties")) {
                if (input == null) throw new IOException("Launcher configuration is missing.");
                config.load(input);
            }
            LaunchOptions options = LaunchOptions.parse(args, config.getProperty("repository"));
            Path original = Path.of(Bootstrap.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (options.help() || pinnedBundle(original, options, config) || (!console && GraphicsEnvironment.isHeadless())) {
                Launcher.main(args);
                return;
            }
            Transfer transfer = new Transfer();
            int code = run(args, options, config, original, new GitHubReleases(options.repository(), transfer), transfer,
                    System.err::println, Duration.ofSeconds(30));
            if (code != 0) System.exit(code);
        } catch (Exception e) {
            String message = e.getMessage() == null ? e.toString() : e.getMessage();
            System.err.println("Launcher: " + message);
            if (!console && !GraphicsEnvironment.isHeadless()) {
                JOptionPane.showMessageDialog(null, message, "Space Invaders Launcher", JOptionPane.ERROR_MESSAGE);
            }
            System.exit(1);
        }
    }

    static boolean pinnedBundle(Path original, LaunchOptions options, Properties config) {
        String version = config.getProperty("bundledVersion", "");
        return version.startsWith("main-") && options.repository().equalsIgnoreCase(config.getProperty("repository"))
                && Files.exists(original.getParent().resolve("lib/space-invaders-" + version + ".jar"));
    }

    static int run(String[] args, LaunchOptions options, Properties config, Path original,
            GitHubReleases releases, Transfer transfer, Consumer<String> status, Duration timeout) throws Exception {
        boolean console = options.checkOnly() || options.play();
        try (LauncherCache cache = new LauncherCache(options.directory(), options.repository())) {
            List<LauncherCache.Version> candidates = new ArrayList<>();
            try { cache.current().ifPresent(candidates::add); }
            catch (IOException e) { status.accept("Launcher recovery: " + e.getMessage()); }
            try { cache.previous().ifPresent(candidates::add); }
            catch (IOException e) { status.accept("Launcher recovery: " + e.getMessage()); }
            try { candidates.add(cache.cache(original, config.getProperty("bundledVersion"))); }
            catch (IOException e) { status.accept("Bundled launcher unavailable: " + e.getMessage()); }
            candidates.removeIf(candidate -> cache.rejected(candidate.sha256()));
            candidates.sort((first, second) -> compare(second.version(), first.version()));
            if (!options.offline()) {
                try {
                    var release = releases.latestLauncher(channel(options));
                    if (release.isPresent() && (candidates.isEmpty()
                            || compare(release.get().version().value(), candidates.get(0).version()) > 0)) {
                        LauncherCache.Version update = download(cache, release.get(), transfer, status);
                        if (update != null) candidates.add(0, update);
                    }
                } catch (IOException e) { status.accept("Launcher update unavailable: " + e.getMessage()); }
            }
            for (LauncherCache.Version candidate : new LinkedHashSet<>(candidates)) {
                try (StartupContext context = StartupContext.create(cache.directory, candidate, args, options, original, config)) {
                    LauncherProcess process;
                    try { process = new LauncherProcess(candidate, context, console); }
                    catch (IOException e) {
                        // An unavailable Java executable does not make the payload itself invalid.
                        status.accept("Could not start launcher " + candidate.version() + ": " + e.getMessage());
                        continue;
                    }
                    try (process) {
                        if (process.awaitStartup(timeout)) {
                            try { cache.activate(candidate); }
                            catch (IOException e) { status.accept("Could not save launcher selection: " + e.getMessage()); }
                            return process.awaitExit();
                        }
                    }
                }
                // Only try another payload after the failed process has stopped successfully.
                try { cache.reject(candidate); }
                catch (IOException e) { status.accept("Could not record failed launcher: " + e.getMessage()); }
                status.accept("Launcher " + candidate.version() + " did not start. Trying a verified fallback.");
            }
            throw new IOException("No working launcher is available. Download a new launcher package; your saved games have been kept.");
        }
    }

    static boolean channel(LaunchOptions options) {
        // CLI selection remains explicit, while the window uses its saved pre-release preference.
        if (options.prereleases() || options.checkOnly() || options.play()) return options.prereleases();
        return LauncherPreferences.prereleases(options.directory());
    }

    private static int compare(String first, String second) {
        var a = ReleaseVersion.parse(first);
        var b = ReleaseVersion.parse(second);
        if (a.isPresent() && b.isPresent()) return a.get().compareTo(b.get());
        return a.isPresent() ? 1 : b.isPresent() ? -1 : 0;
    }

    private static LauncherCache.Version download(LauncherCache cache, GitHubReleases.LauncherRelease release,
            Transfer transfer, Consumer<String> status) throws IOException {
        if (release.launcher().size() < 1 || release.launcher().size() > LauncherCache.MAX_JAR) {
            throw new IOException("The launcher download has an unsupported size.");
        }
        var checksum = Pattern.compile("([a-fA-F0-9]{64})[ \\t]+\\*?" + Pattern.quote(release.launcher().name()))
                .matcher(transfer.text(release.checksum().url(), 8192).strip());
        if (!checksum.matches()) throw new IOException("The launcher checksum file is invalid.");
        String hash = checksum.group(1).toLowerCase(java.util.Locale.ROOT);
        if (cache.rejected(hash)) return null;
        Path download = Files.createTempFile(cache.directory, "download-", ".part");
        try {
            status.accept("Downloading launcher " + release.version().value() + "...");
            transfer.download(release.launcher().url(), download, release.launcher().size(), status);
            if (!hash.equals(Installation.digest(download))) throw new IOException("The launcher update checksum does not match.");
            return cache.cache(download, release.version().value());
        } finally { Files.deleteIfExists(download); }
    }
}
