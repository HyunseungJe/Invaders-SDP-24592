package launcher;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Properties;
import java.util.UUID;

/** Protocol 1 handoff: Unicode arguments and bundle paths travel through a file, not the Windows command line. */
final class StartupContext implements AutoCloseable {
    static final String PROPERTY = "invaders.launcher.context";
    final Path file;
    final Path readyFile;
    final String token;
    final String version;
    final String[] arguments;
    final Path bundle;
    final String bundleVersion;
    final String bundleRepository;
    private boolean acknowledged;

    private StartupContext(Path file, Properties values) throws IOException {
        this.file = file;
        try {
            if (!"1".equals(values.getProperty("protocol"))) throw new IllegalArgumentException();
            token = values.getProperty("token", "");
            if (!token.matches("[a-f0-9-]{36}")) throw new IllegalArgumentException();
            readyFile = file.resolveSibling("start-" + token + ".ready");
            version = values.getProperty("version", "");
            int count = Integer.parseInt(values.getProperty("arguments"));
            if (count < 0 || count > 256) throw new IllegalArgumentException();
            arguments = new String[count];
            for (int i = 0; i < count; i++) {
                arguments[i] = values.getProperty("argument." + i);
                if (arguments[i] == null) throw new IllegalArgumentException();
            }
            bundle = Path.of(values.getProperty("bundle"));
            bundleVersion = values.getProperty("bundleVersion");
            bundleRepository = values.getProperty("bundleRepository");
            if (!bundle.isAbsolute() || bundleVersion == null || bundleRepository == null) throw new IllegalArgumentException();
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new IOException("Invalid launcher startup context.", e);
        }
    }

    static StartupContext create(Path directory, LauncherCache.Version launcher, String[] arguments,
            LaunchOptions options, Path originalJar, Properties config) throws IOException {
        Properties values = new Properties();
        String token = UUID.randomUUID().toString();
        values.setProperty("protocol", "1");
        values.setProperty("token", token);
        values.setProperty("version", launcher.version());
        // Preserve every option, but resolve relative data paths before changing the child working directory.
        var forwarded = new ArrayList<>(Arrays.asList(arguments));
        forwarded.addAll(java.util.List.of("--repository", options.repository(), "--data-dir", options.directory().toString()));
        if (forwarded.size() > 256) throw new IOException("Too many launcher arguments.");
        values.setProperty("arguments", Integer.toString(forwarded.size()));
        for (int i = 0; i < forwarded.size(); i++) values.setProperty("argument." + i, forwarded.get(i));
        String bundledVersion = config.getProperty("bundledVersion");
        values.setProperty("bundle", originalJar.getParent().resolve("lib/space-invaders-" + bundledVersion + ".jar").toString());
        values.setProperty("bundleVersion", bundledVersion);
        values.setProperty("bundleRepository", config.getProperty("repository"));
        Path file = directory.resolve("start-" + token + ".properties");
        try (OutputStream output = Files.newOutputStream(file, StandardOpenOption.CREATE_NEW)) {
            values.store(output, "Launcher startup");
        }
        return new StartupContext(file, values);
    }

    static StartupContext load() throws IOException {
        String value = System.getProperty(PROPERTY);
        if (value == null) return null;
        Path file = Path.of(value).toAbsolutePath().normalize();
        return new StartupContext(file, LauncherCache.properties(file));
    }

    void acknowledge() throws IOException {
        if (acknowledged) return;
        String actual = Launcher.class.getPackage().getImplementationVersion();
        if (!version.equals(actual)) throw new IOException("The started launcher does not match the selected version.");
        Files.writeString(readyFile, token + "\n" + actual, StandardOpenOption.CREATE_NEW);
        acknowledged = true;
    }

    boolean ready() throws IOException {
        return Files.isRegularFile(readyFile) && Files.size(readyFile) < 256
                && Files.readString(readyFile).equals(token + "\n" + version);
    }

    boolean acknowledged() { return acknowledged; }

    @Override public void close() throws IOException {
        Files.deleteIfExists(readyFile);
        Files.deleteIfExists(file);
    }
}
