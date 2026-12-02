package launcher;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Optional;
import java.util.Properties;
import java.util.jar.JarFile;

/** Launcher code and recovery records, separate from game versions and saves. */
final class LauncherCache implements AutoCloseable {
    static final int PROTOCOL = 1;
    static final long MAX_JAR = 16L * 1024 * 1024;
    record Version(String version, Path jar, String sha256) { }

    final Path directory;
    private final String repository;
    private final FileChannel channel;
    private final FileLock lock;

    LauncherCache(Path data, String repository) throws IOException {
        this.repository = repository;
        directory = data.toAbsolutePath().normalize().resolve("launcher");
        Files.createDirectories(directory);
        channel = FileChannel.open(directory.resolve("bootstrap.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        FileLock acquired;
        try {
            acquired = channel.tryLock();
        } catch (OverlappingFileLockException e) {
            acquired = null;
        } catch (IOException e) {
            channel.close();
            throw e;
        }
        if (acquired == null) {
            channel.close();
            throw new IOException("Another launcher is using this game folder. Close it first.");
        }
        lock = acquired;
        try {
            for (Path owner : new Path[] { data.resolve("repository.txt"), directory.resolve("repository.txt") }) {
                if (Files.exists(owner) && !Files.readString(owner).strip().equalsIgnoreCase(repository)) {
                    throw new IOException("This game folder belongs to a different repository. Use another --data-dir.");
                }
            }
            if (!Files.exists(directory.resolve("repository.txt"))) {
                Files.writeString(directory.resolve("repository.txt"), repository, StandardOpenOption.CREATE_NEW);
            }
        } catch (IOException e) {
            close();
            throw e;
        }
    }

    Optional<Version> current() throws IOException { return read("current.properties"); }
    Optional<Version> previous() throws IOException { return read("previous.properties"); }

    private Optional<Version> read(String name) throws IOException {
        Path pointer = directory.resolve(name);
        if (!Files.exists(pointer)) return Optional.empty();
        Properties values = properties(pointer);
        String version = values.getProperty("version", "");
        String hash = values.getProperty("sha256", "");
        if (!repository.equalsIgnoreCase(values.getProperty("repository", ""))
                || !Installation.safeVersion(version) || !hash.matches("[a-f0-9]{64}")) {
            throw new IOException("Invalid cached launcher version data.");
        }
        Path jar = path(version, hash);
        if (!Files.isRegularFile(jar) || !hash.equals(Installation.digest(jar))) {
            throw new IOException("The cached launcher is missing or damaged.");
        }
        validate(jar, version);
        return Optional.of(new Version(version, jar, hash));
    }

    Version cache(Path source, String version) throws IOException {
        validate(source, version);
        String hash = Installation.digest(source);
        Path target = path(version, hash);
        Files.createDirectories(target.getParent());
        if (!Files.isRegularFile(target) || !hash.equals(Installation.digest(target))) {
            Path staged = Files.createTempFile(target.getParent(), "launcher-", ".part");
            try {
                Files.copy(source, staged, StandardCopyOption.REPLACE_EXISTING);
                if (!hash.equals(Installation.digest(staged))) throw new IOException("Launcher copy failed verification.");
                Files.move(staged, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(staged); }
        }
        return new Version(version, target, hash);
    }

    void activate(Version next) throws IOException {
        Optional<Version> old;
        try { old = current(); } catch (IOException e) { old = Optional.empty(); }
        if (old.isPresent() && old.get().equals(next)) return;
        if (old.isPresent() && !rejected(old.get().sha256())) write("previous.properties", old.get());
        write("current.properties", next);
    }

    boolean rejected(String hash) { return Files.exists(directory.resolve("rejected").resolve(hash)); }

    void reject(Version version) throws IOException {
        Files.createDirectories(directory.resolve("rejected"));
        Files.writeString(directory.resolve("rejected").resolve(version.sha256()), version.version());
    }

    private void write(String name, Version version) throws IOException {
        Properties values = new Properties();
        values.setProperty("repository", repository);
        values.setProperty("version", version.version());
        values.setProperty("sha256", version.sha256());
        Path staged = Files.createTempFile(directory, "version-", ".part");
        try {
            try (OutputStream output = Files.newOutputStream(staged)) { values.store(output, "Installed launcher"); }
            try (FileChannel file = FileChannel.open(staged, StandardOpenOption.WRITE)) { file.force(true); }
            Files.move(staged, directory.resolve(name), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(staged); }
    }

    private Path path(String version, String hash) {
        return directory.resolve("versions").resolve(version).resolve(hash + ".jar");
    }

    static Properties properties(Path file) throws IOException {
        if (Files.size(file) > 1024 * 1024) throw new IOException("Launcher metadata is too large.");
        Properties values = new Properties();
        try (InputStream input = Files.newInputStream(file)) { values.load(input); }
        catch (IllegalArgumentException e) { throw new IOException("Invalid launcher metadata.", e); }
        return values;
    }

    static void validate(Path file, String version) throws IOException {
        if (!Installation.safeVersion(version) || Files.size(file) > MAX_JAR) {
            throw new IOException("Unsupported launcher version or JAR size.");
        }
        try (JarFile jar = new JarFile(file.toFile())) {
            var attributes = jar.getManifest() == null ? null : jar.getManifest().getMainAttributes();
            if (attributes == null || !version.equals(attributes.getValue("Implementation-Version"))
                    || !Integer.toString(PROTOCOL).equals(attributes.getValue("Launcher-Protocol"))
                    || !"17".equals(attributes.getValue("Launcher-Java"))
                    || !"launcher.Bootstrap".equals(attributes.getValue("Main-Class"))
                    || jar.getJarEntry("launcher/Launcher.class") == null
                    || jar.getJarEntry("launcher/StartupContext.class") == null
                    || jar.getJarEntry("launcher.properties") == null) {
                throw new IOException("The launcher is incompatible with this bootstrap. Download a new launcher package.");
            }
            long expanded = 0;
            var entries = jar.entries();
            byte[] buffer = new byte[64 * 1024];
            while (entries.hasMoreElements()) {
                try (InputStream input = jar.getInputStream(entries.nextElement())) {
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        expanded += count;
                        if (expanded > 64L * 1024 * 1024) throw new IOException("Expanded launcher JAR is too large.");
                    }
                }
            }
        } catch (SecurityException e) { throw new IOException("Launcher JAR signature verification failed.", e); }
    }

    @Override public void close() throws IOException {
        try { lock.release(); } finally { channel.close(); }
    }
}
