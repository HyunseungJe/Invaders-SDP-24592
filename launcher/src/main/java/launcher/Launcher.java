package launcher;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.Properties;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public final class Launcher {
    private Launcher() { }

    public static void main(String[] args) {
        boolean console = false;
        StartupContext context = null;
        try {
            context = StartupContext.load();
            if (context != null) args = context.arguments;
            console = java.util.Arrays.stream(args).anyMatch(arg ->
                    arg.equals("--check-only") || arg.equals("--play") || arg.equals("--help") || arg.equals("-h"));
            Properties config = new Properties();
            try (InputStream input = Launcher.class.getResourceAsStream("/launcher.properties")) {
                if (input == null) throw new IOException("Launcher configuration is missing.");
                config.load(input);
            }
            LaunchOptions options = LaunchOptions.parse(args, config.getProperty("repository"));
            if (options.help()) {
                System.out.println("""
                        Space Invaders Launcher — Java 17+
                        java -jar space-invaders-launcher.jar [options]
                          --repository OWNER/REPO   GitHub repository to update from
                          --data-dir PATH           Game cache and save directory
                          --include-prereleases     Include vMAJOR.MINOR.PATCH-rcN releases
                          --offline                 Use installed launcher/game files without network access
                          --check-only              Update without opening a window or starting the game
                          --play                    Update, then start the game without the launcher window
                          --help                    Show this help
                        Startup checks for launcher updates before checking the game.
                        Without --check-only or --play, the launcher checks for updates and shows a Play button.
                        """);
                return;
            }
            if (!console && GraphicsEnvironment.isHeadless()) {
                throw new IOException("No graphical display is available. Use --check-only to install an update.");
            }
            if (console) {
                int code;
                try (Installation installation = openInstallation(options, context)) {
                    Updater updater = createUpdater(installation, options, config, context);
                    if (context != null) context.acknowledge();
                    Updater.Result result = updater.refresh(options.offline(), options.prereleases(), System.out::println);
                    System.out.println(result.message() + " (" + result.installed().version() + ")");
                    if (result.warning() != null) System.err.println(result.warning());
                    code = options.play() ? GameRunner.start(result.installed(), installation.directory).waitFor() : 0;
                }
                if (code != 0) System.exit(code);
            } else {
                openWindow(options, config, context);
            }
        } catch (Exception e) {
            String message = e.getMessage() == null ? e.toString() : e.getMessage();
            System.err.println("Launcher: " + message);
            if (!console && !GraphicsEnvironment.isHeadless() && (context == null || context.acknowledged())) {
                JOptionPane.showMessageDialog(null, message, "Space Invaders Launcher", JOptionPane.ERROR_MESSAGE);
            }
            System.exit(1);
        }
    }

    private static Updater createUpdater(Installation installation, LaunchOptions options, Properties config, StartupContext context)
            throws URISyntaxException {
        Transfer transfer = new Transfer();
        String bundledVersion = context == null ? config.getProperty("bundledVersion") : context.bundleVersion;
        Path location = Path.of(Launcher.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Path bundle = context == null ? location.getParent().resolve("lib/space-invaders-" + bundledVersion + ".jar") : context.bundle;
        String bundleRepository = context == null ? config.getProperty("repository") : context.bundleRepository;
        // A launcher pointed at another repository must not seed it with this repository's bundle.
        if (!options.repository().equalsIgnoreCase(bundleRepository)) bundle = null;
        return new Updater(installation, new GitHubReleases(options.repository(), transfer),
                transfer, bundle, bundledVersion);
    }

    private static Installation openInstallation(LaunchOptions options, StartupContext context) throws IOException {
        try { return new Installation(options.directory(), options.repository()); }
        catch (IOException e) {
            // A busy or inaccessible game folder is an operational error, not a broken launcher payload.
            if (context != null) context.acknowledge();
            throw e;
        }
    }

    private static void openWindow(LaunchOptions options, Properties config, StartupContext context) throws Exception {
        Installation installation = openInstallation(options, context);
        try {
            Updater updater = createUpdater(installation, options, config, context);
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            SwingUtilities.invokeAndWait(() -> new LauncherWindow(installation, updater, options).open());
            if (context != null) context.acknowledge();
        } catch (Exception e) {
            try { installation.close(); } catch (IOException closeFailure) { e.addSuppressed(closeFailure); }
            throw e;
        }
    }

}
