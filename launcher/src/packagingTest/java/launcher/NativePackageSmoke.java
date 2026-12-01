package launcher;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.zip.ZipFile;

/** Runs the delivered native launcher with system Java removed from its environment. */
public final class NativePackageSmoke {
    private static final String REPOSITORY = "ogaji/Invaders-SDP-24592";

    public static void main(String[] args) throws Exception {
        Path archive = Path.of(args[0]).toAbsolutePath();
        Path gameJar = Path.of(args[1]).toAbsolutePath();
        String expected = Installation.digest(archive) + "  " + archive.getFileName();
        require(expected.equals(Files.readString(Path.of(archive + ".sha256")).strip()), "Package checksum mismatch");
        Path root = Path.of("launcher/build/native-smoke").toAbsolutePath();
        Files.createDirectories(root);
        // Mix scripts so an ANSI code page cannot represent the whole installation path.
        Path work = Files.createTempDirectory(root, "pkg 한-数据-א-");
        Path data = work.resolve("data");
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        boolean windows = os.startsWith("windows");
        boolean mac = os.startsWith("mac");
        Path mount = work.resolve("mounted");
        boolean mounted = false;
        try {
            Path image;
            if (windows) {
                unzip(archive, work);
                image = work.resolve("InvadersLauncher");
            } else if (mac) {
                Files.createDirectories(mount);
                command(work, List.of("/usr/bin/hdiutil", "attach", "-readonly", "-nobrowse",
                        "-mountpoint", mount.toString(), archive.toString()));
                mounted = true;
                image = mount.resolve("InvadersLauncher.app");
            } else {
                command(work, List.of("tar", "-xzf", archive.toString(), "-C", work.toString()));
                image = work.resolve("InvadersLauncher");
            }
            Path executable = image.resolve(windows ? "InvadersLauncher-console.exe"
                    : mac ? "Contents/MacOS/InvadersLauncher" : "bin/InvadersLauncher");
            require(Files.isExecutable(executable), "Native launcher is not executable");
            require(run(work, executable, 0, "--help").contains("Space Invaders Launcher"), "Missing CLI help");
            String empty = run(work, executable, 1, "--offline", "--check-only", "--data-dir", data.toString());
            require(empty.contains("No game is installed"), "Empty installation did not report its original error");

            try (Installation installation = new Installation(data, REPOSITORY)) {
                installation.install(gameJar, "0.0.0-smoke");
            }
            run(work, executable, 0, "--offline", "--check-only", "--data-dir", data.toString());
            if (windows) {
                run(work, image.resolve("InvadersLauncher.exe"), 0,
                        "--offline", "--check-only", "--data-dir", data.toString());
            }

            Path fixture = fixture(work, gameJar);
            Path saves = data.resolve("saves");
            Files.createDirectories(saves);
            Files.writeString(saves.resolve("scores"), "saved-score\n");
            Files.writeString(saves.resolve("player_assets.properties"), "credits=123\n");
            try (Installation installation = new Installation(data, REPOSITORY)) {
                installation.install(fixture, "0.0.1-smoke");
            }
            run(work, executable, 0, "--offline", "--play", "--data-dir", data.toString());
            Path childHome = Path.of(Files.readString(saves.resolve("child-java-home.txt"))).toRealPath();
            require(childHome.startsWith(image.toRealPath()), "Game used system Java instead of the bundled runtime");
            require(Files.isSameFile(saves, Path.of(Files.readString(saves.resolve("child-process.txt")))),
                    "Game did not use the persistent save directory");
            require(Files.readString(saves.resolve("scores")).equals("saved-score\n"), "Scores changed");
            require(Files.readString(saves.resolve("player_assets.properties")).equals("credits=123\n"), "Purchases changed");
            run(work, executable, 0, "--offline", "--check-only", "--data-dir", data.toString());
            try (Installation installation = new Installation(data, REPOSITORY)) {
                require(installation.current().orElseThrow().version().equals("0.0.1-smoke"), "Cache version changed");
            }
            System.out.println("Native package smoke passed: " + archive.getFileName());
            System.out.println("Logs and isolated data: " + work);
        } finally {
            if (mounted) command(work, List.of("/usr/bin/hdiutil", "detach", mount.toString()));
        }
    }

    private static String run(Path work, Path executable, int expected, String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of(executable.toString()));
        command.addAll(List.of(args));
        ProcessBuilder builder = new ProcessBuilder(command).directory(work.toFile());
        builder.environment().keySet().removeIf(key -> key.equalsIgnoreCase("PATH") || key.equalsIgnoreCase("JAVA_HOME")
                || key.equalsIgnoreCase("JAVA_TOOL_OPTIONS") || key.equalsIgnoreCase("_JAVA_OPTIONS")
                || key.equalsIgnoreCase("JDK_JAVA_OPTIONS"));
        Path noJava = work.resolve("no-system-java");
        Files.createDirectories(noJava);
        builder.environment().put("PATH", noJava.toString());
        builder.environment().put("JAVA_HOME", noJava.toString());
        return execute(builder, work, expected);
    }

    private static void command(Path work, List<String> command) throws Exception {
        execute(new ProcessBuilder(command).directory(work.toFile()), work, 0);
    }

    private static String execute(ProcessBuilder builder, Path work, int expected) throws Exception {
        Path log = Files.createTempFile(work, "process-", ".log");
        Process process = builder.redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            require(process.waitFor(90, TimeUnit.SECONDS), "Process timed out; see " + log);
            String output = Files.readString(log);
            require(process.exitValue() == expected, "Expected exit " + expected + ", got " + process.exitValue() + ": " + output);
            return output;
        } finally {
            if (process.isAlive()) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
                process.waitFor(5, TimeUnit.SECONDS);
            }
        }
    }

    private static Path fixture(Path work, Path gameJar) throws IOException {
        Path fixture = work.resolve("smoke-game.jar");
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, "engine.Core");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(fixture), manifest);
                JarFile game = new JarFile(gameJar.toFile())) {
            output.putNextEntry(new JarEntry("engine/Core.class"));
            try (var input = NativePackageSmoke.class.getResourceAsStream("/engine/Core.class")) { input.transferTo(output); }
            output.closeEntry();
            output.putNextEntry(new JarEntry("font.ttf"));
            try (var input = game.getInputStream(game.getJarEntry("font.ttf"))) { input.transferTo(output); }
            output.closeEntry();
        }
        return fixture;
    }

    private static void unzip(Path archive, Path directory) throws IOException {
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                Path target = directory.resolve(entry.getName()).normalize();
                require(target.startsWith(directory), "Unsafe ZIP path");
                if (entry.isDirectory()) Files.createDirectories(target);
                else {
                    Files.createDirectories(target.getParent());
                    try (var input = zip.getInputStream(entry)) { Files.copy(input, target); }
                }
            }
        }
    }

    private static void require(boolean condition, String message) throws IOException {
        if (!condition) throw new IOException(message);
    }
}
