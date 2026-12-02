package launcher;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import javax.tools.ToolProvider;

import static org.junit.jupiter.api.Assertions.*;

class BootstrapTest {
    @TempDir Path temporary;
    private Path data;
    private Path bundled;
    private Path fixtureClass;
    private HttpServer server;
    private URI api;
    private final Transfer transfer = new Transfer(true);
    private final Properties config = new Properties();
    private final Map<String, byte[]> responses = new ConcurrentHashMap<>();
    private final Map<String, Integer> requests = new ConcurrentHashMap<>();
    private final List<String> messages = new ArrayList<>();

    @BeforeEach void setUp() throws Exception {
        data = temporary.resolve("data 한-数据-א with spaces");
        Files.createDirectories(data);
        config.setProperty("repository", "test/game");
        config.setProperty("bundledVersion", "1.0.0");
        compileProbe();
        bundled = payload("1.0.0", "ok", true);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().toString();
            requests.merge(path, 1, Integer::sum);
            byte[] bytes = responses.get(path);
            exchange.sendResponseHeaders(bytes == null ? 404 : 200, bytes == null ? -1 : bytes.length);
            if (bytes != null) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        api = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/");
    }

    @AfterEach void tearDown() { server.stop(0); }

    @Test void updatesOnceAndPreservesArgumentsSettingsSavesAndOriginalPackage() throws Exception {
        Files.createDirectories(data.resolve("saves"));
        Files.writeString(data.resolve("saves/scores"), "saved-score\n");
        Files.writeString(data.resolve("saves/player_assets.properties"), "credits=123\n");
        Files.writeString(data.resolve("settings.properties"), "prereleases=false\n");
        String original = Installation.digest(bundled);
        publish("2.0.0", "ok");
        assertEquals(0, run(false));
        assertEquals("2.0.0", selected());
        assertEquals("2.0.0", Files.readString(data.resolve("probe-version")));
        assertEquals(data.toString(), Files.readString(data.resolve("probe-directory")));
        assertEquals("test/game", Files.readString(data.resolve("probe-repository")));
        assertEquals(0, run(false));
        assertEquals(1, requests.get("/download/space-invaders-launcher.jar"));
        assertEquals(original, Installation.digest(bundled));
        assertEquals("saved-score\n", Files.readString(data.resolve("saves/scores")));
        assertEquals("credits=123\n", Files.readString(data.resolve("saves/player_assets.properties")));
        assertEquals("prereleases=false\n", Files.readString(data.resolve("settings.properties")));
        assertNoTemporaryFiles();
    }

    @Test void offlineStartupUsesCachedLauncherWithoutAnyNetworkRequest() throws Exception {
        publish("2.0.0", "ok");
        assertEquals(0, run(false));
        requests.clear();
        responses.clear();
        assertEquals(0, run(true));
        assertEquals("2.0.0", selected());
        assertTrue(requests.isEmpty());
    }

    @ParameterizedTest @ValueSource(strings = { "missing-checksum", "missing-jar", "checksum", "truncated", "duplicate", "metadata", "incompatible", "version" })
    void invalidUpdatesKeepTheWorkingLauncher(String defect) throws Exception {
        assertEquals(0, run(true));
        JsonObject release = publish("2.0.0", "ok");
        switch (defect) {
            case "missing-checksum" -> release.getAsJsonArray("assets").remove(1);
            case "missing-jar" -> release.getAsJsonArray("assets").remove(0);
            case "checksum" -> responses.put("/download/space-invaders-launcher.jar.sha256",
                    ("0".repeat(64) + "  space-invaders-launcher.jar\n").getBytes(StandardCharsets.UTF_8));
            case "truncated" -> release.getAsJsonArray("assets").get(0).getAsJsonObject().addProperty("size",
                    responses.get("/download/space-invaders-launcher.jar").length + 1);
            case "duplicate" -> release.getAsJsonArray("assets").add(release.getAsJsonArray("assets").get(0).deepCopy());
            case "metadata" -> release.addProperty("tag_name", "not-a-version");
            case "incompatible" -> release = publishJar("2.0.0", payload("2.0.0", "ok", false));
            case "version" -> release = publishJar("2.0.0", payload("9.0.0", "ok", true));
            default -> throw new AssertionError(defect);
        }
        latest(release);
        assertEquals(0, run(false));
        assertEquals("1.0.0", selected());
        assertEquals("1.0.0", Files.readString(data.resolve("probe-version")));
        assertFalse(Files.exists(data.resolve("entered-2.0.0")), "An invalid update must never execute");
        assertTrue(messages.stream().anyMatch(message -> message.startsWith("Launcher update unavailable:")), messages.toString());
        assertNoTemporaryFiles();
    }

    @Test void oldReleaseWithoutLauncherAssetsAndServerFailureUseTheFallback() throws Exception {
        assertEquals(0, run(false)); // A 404 means no published release.
        JsonObject old = publish("2.0.0", "ok");
        old.add("assets", new JsonArray());
        latest(old);
        assertEquals(0, run(false));
        responses.put("/repos/test/game/releases/latest", "not JSON".getBytes(StandardCharsets.UTF_8));
        assertEquals(0, run(false));
        assertEquals("1.0.0", selected());
        assertFalse(requests.containsKey("/download/space-invaders-launcher.jar"));
    }

    @ParameterizedTest @ValueSource(strings = { "fail", "early-exit", "hang" })
    void failedStartupRollsBackWithoutRetryingTheSamePayload(String mode) throws Exception {
        assertEquals(0, run(true));
        publish("2.0.0", mode);
        assertEquals(0, run(false));
        assertEquals("1.0.0", selected());
        assertTrue(Files.exists(data.resolve("entered-2.0.0")));
        long pid = Long.parseLong(Files.readString(data.resolve("entered-2.0.0")));
        assertFalse(ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false));
        assertEquals(0, run(false));
        assertEquals(1, requests.get("/download/space-invaders-launcher.jar"));
        assertNoTemporaryFiles();
    }

    @Test void aFailureAfterStartupPreservesTheExitCodeWithoutRollingBack() throws Exception {
        publish("2.0.0", "operation-failed");
        assertEquals(7, run(false));
        assertEquals("2.0.0", selected());
        assertEquals(7, run(true));
        assertFalse(Files.exists(data.resolve("launcher/rejected")));
    }

    @Test void inabilityToRecordARejectedPayloadStillAllowsTheWorkingFallback() throws Exception {
        assertEquals(0, run(true));
        Files.writeString(data.resolve("launcher/rejected"), "not a directory");
        publish("2.0.0", "fail");
        assertEquals(0, run(false));
        assertEquals("1.0.0", selected());
        assertTrue(messages.stream().anyMatch(message -> message.startsWith("Could not record failed launcher:")));
    }

    @Test void aMissingJavaExecutableDoesNotQuarantineValidLauncherCode() throws Exception {
        assertEquals(0, run(true));
        String javaHome = System.getProperty("java.home");
        try {
            System.setProperty("java.home", temporary.resolve("missing-runtime").toString());
            assertThrows(IOException.class, () -> run(true));
        } finally { System.setProperty("java.home", javaHome); }
        assertFalse(Files.exists(data.resolve("launcher/rejected")));
        assertEquals(0, run(true));
        assertEquals("1.0.0", selected());
    }

    @Test void damagedCurrentLauncherRecoversPreviousAndDamagedFirstCacheCanBeRepaired() throws Exception {
        assertEquals(0, run(true));
        try (LauncherCache cache = new LauncherCache(data, "test/game")) {
            Files.writeString(cache.current().orElseThrow().jar(), "damaged first cache");
        }
        assertEquals(0, run(true));
        publish("2.0.0", "ok");
        assertEquals(0, run(false));
        try (LauncherCache cache = new LauncherCache(data, "test/game")) {
            assertEquals("1.0.0", cache.previous().orElseThrow().version());
            Files.writeString(cache.current().orElseThrow().jar(), "damaged newer cache");
        }
        assertEquals(0, run(true));
        assertEquals("1.0.0", selected());
    }

    @Test void channelSelectionHonorsSavedUiPreferencesAndExplicitCliFlags() throws Exception {
        Files.writeString(data.resolve("settings.properties"), "prereleases=true\n");
        assertTrue(Bootstrap.channel(options(false)));
        assertFalse(Bootstrap.channel(options(false, "--check-only")));
        assertTrue(Bootstrap.channel(options(false, "--check-only", "--include-prereleases")));
        JsonObject rc = publish("2.0.0-rc1", "ok");
        JsonArray entries = new JsonArray();
        entries.add(rc);
        responses.put("/repos/test/game/releases?per_page=100&page=1", entries.toString().getBytes(StandardCharsets.UTF_8));
        assertEquals(0, run(false, "--include-prereleases"));
        assertEquals("2.0.0-rc1", selected());
        assertTrue(requests.containsKey("/repos/test/game/releases?per_page=100&page=1"));
        publish("1.5.0", "ok");
        assertEquals(0, run(false));
        assertEquals("2.0.0-rc1", selected());
        publish("2.0.0", "ok");
        assertEquals(0, run(false));
        assertEquals("2.0.0", selected());
    }

    @ParameterizedTest @ValueSource(strings = { "prereleases=\\uQQQQ\n", "prereleases=\\u12" })
    void invalidPreferencesDoNotQuarantineLaunchersAndCanBeCorrected(String contents) throws Exception {
        bundled = payload("1.0.0", "preferences", true);
        Path game = temporary.resolve("game.jar");
        writeGame(game);
        try (Installation installed = new Installation(data, "test/game")) { installed.install(game, "1.0.0"); }
        byte[] gamePointer = Files.readAllBytes(data.resolve("current.properties"));
        Files.createDirectories(data.resolve("saves"));
        Files.writeString(data.resolve("saves/scores"), "saved-score\n");
        Path settings = data.resolve("settings.properties");
        Files.writeString(settings, contents);
        assertFalse(Bootstrap.channel(options(false)));
        assertTrue(Bootstrap.channel(options(false, "--include-prereleases")));

        assertEquals(0, run(true));
        assertEquals("1.0.0", selected());
        assertEquals("false", Files.readString(data.resolve("probe-prereleases")));
        assertFalse(Files.exists(data.resolve("launcher/rejected")));

        publish("2.0.0", "preferences");
        assertEquals(0, run(false));
        assertEquals("2.0.0", selected());
        assertEquals("false", Files.readString(data.resolve("probe-prereleases")));
        assertFalse(Files.exists(data.resolve("launcher/rejected")));

        Files.writeString(settings, "prereleases=true\n");
        assertTrue(Bootstrap.channel(options(false)));
        assertFalse(Bootstrap.channel(options(false, "--check-only")));
        assertEquals(0, run(true));
        assertEquals("2.0.0", selected());
        assertEquals("true", Files.readString(data.resolve("probe-prereleases")));
        assertFalse(Files.exists(data.resolve("launcher/rejected")));
        assertArrayEquals(gamePointer, Files.readAllBytes(data.resolve("current.properties")));
        assertEquals("saved-score\n", Files.readString(data.resolve("saves/scores")));
        assertNoTemporaryFiles();
    }

    @Test void runningLauncherKeepsBothLocksUntilItsProcessExits() throws Exception {
        publish("2.0.0", "running");
        var worker = Executors.newSingleThreadExecutor();
        var running = worker.submit(() -> run(false));
        try {
            long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
            while (!Files.exists(data.resolve("probe-version")) && System.nanoTime() < deadline) Thread.sleep(50);
            assertTrue(Files.exists(data.resolve("probe-version")));
            assertThrows(IOException.class, () -> new LauncherCache(data, "test/game"));
            assertThrows(IOException.class, () -> new Installation(data, "test/game"));
        } finally {
            Files.writeString(data.resolve("stop"), "stop");
            worker.shutdown();
        }
        assertEquals(0, running.get(15, TimeUnit.SECONDS));
        try (LauncherCache cache = new LauncherCache(data, "test/game");
                Installation game = new Installation(data, "test/game")) {
            assertTrue(cache.current().isPresent());
            assertTrue(game.current().isEmpty());
        }
    }

    @Test void aDataFolderOwnedByAnotherRepositoryIsRejectedBeforeDownloading() throws Exception {
        Files.writeString(data.resolve("repository.txt"), "other/game");
        assertThrows(IOException.class, () -> run(false));
        assertTrue(requests.isEmpty());
    }

    @Test void realUpdatedLauncherRetainsTheOriginalBundleAndCliErrorSemantics() throws Exception {
        Path actual = actualPayload("2.0.0");
        bundled = actualPayload("1.0.0");
        Files.createDirectories(bundled.getParent().resolve("lib"));
        writeGame(bundled.getParent().resolve("lib/space-invaders-1.0.0.jar"));
        try (LauncherCache cache = new LauncherCache(data, "test/game")) { cache.activate(cache.cache(actual, "2.0.0")); }
        assertEquals(0, run(true));
        assertEquals("2.0.0", selected());
        try (Installation game = new Installation(data, "test/game")) {
            assertEquals("1.0.0", game.current().orElseThrow().version());
        }
        // A legitimate game failure after the startup handshake must not quarantine the launcher.
        Files.writeString(data.resolve("saves"), "not a directory");
        assertEquals(1, run(true, "--play"));
        assertEquals("2.0.0", selected());
        assertFalse(Files.exists(data.resolve("launcher/rejected")));
    }

    @Test void fullMainZipBypassesSelfUpdateAndPreservesReleaseLauncherRecords() throws Exception {
        // Main ZIP scripts already require ASCII relative arguments with an unpatched system Java 17.
        data = temporary.resolve("main-data");
        assertEquals(0, run(true));
        byte[] pointer = Files.readAllBytes(data.resolve("launcher/current.properties"));
        Path main = actualPayload("main-123456789abc");
        Files.createDirectories(main.getParent().resolve("lib"));
        writeGame(main.getParent().resolve("lib/space-invaders-main-123456789abc.jar"));
        Path log = temporary.resolve("main.log");
        Process process = new ProcessBuilder(GameRunner.command(main, data).get(0), "-Dfile.encoding=UTF-8", "-jar", main.getFileName().toString(),
                "--offline", "--check-only", "--data-dir", main.getParent().relativize(data).toString())
                .directory(main.getParent().toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            assertTrue(process.waitFor(20, TimeUnit.SECONDS));
            assertEquals(0, process.exitValue(), Files.readString(log));
            assertTrue(Files.readString(log).contains("main-123456789abc"));
            assertArrayEquals(pointer, Files.readAllBytes(data.resolve("launcher/current.properties")));
        } finally { if (process.isAlive()) process.destroyForcibly(); }
    }

    private LaunchOptions options(boolean offline, String... extra) {
        List<String> args = new ArrayList<>(List.of("--repository", "test/game", "--data-dir", data.toString()));
        if (offline) args.add("--offline");
        args.addAll(List.of(extra));
        return LaunchOptions.parse(args.toArray(String[]::new), "test/game");
    }

    private int run(boolean offline, String... extra) throws Exception {
        List<String> args = new ArrayList<>();
        args.add(java.util.Arrays.asList(extra).contains("--play") ? "--play" : "--check-only");
        if (offline) args.add("--offline");
        for (String argument : extra) if (!argument.equals("--play")) args.add(argument);
        LaunchOptions options = options(offline, args.toArray(String[]::new));
        return Bootstrap.run(args.toArray(String[]::new), options, config, bundled,
                new GitHubReleases(api, "test/game", transfer), transfer, messages::add, Duration.ofSeconds(5));
    }

    private String selected() throws IOException {
        try (LauncherCache cache = new LauncherCache(data, "test/game")) { return cache.current().orElseThrow().version(); }
    }

    private void assertNoTemporaryFiles() throws IOException {
        try (var files = Files.walk(data.resolve("launcher"))) {
            assertTrue(files.noneMatch(file -> file.toString().endsWith(".part") || file.getFileName().toString().startsWith("start-")));
        }
    }

    private JsonObject publish(String version, String mode) throws IOException { return publishJar(version, payload(version, mode, true)); }

    private JsonObject publishJar(String version, Path jar) throws IOException {
        String name = "space-invaders-launcher.jar";
        byte[] bytes = Files.readAllBytes(jar);
        byte[] checksum = (Installation.digest(jar) + "  " + name + "\n").getBytes(StandardCharsets.UTF_8);
        responses.put("/download/" + name, bytes);
        responses.put("/download/" + name + ".sha256", checksum);
        JsonObject release = new JsonObject();
        release.addProperty("tag_name", "v" + version);
        release.addProperty("draft", false);
        release.addProperty("prerelease", version.contains("-rc"));
        JsonArray assets = new JsonArray();
        assets.add(asset(name, bytes.length));
        assets.add(asset(name + ".sha256", checksum.length));
        release.add("assets", assets);
        latest(release);
        return release;
    }

    private JsonObject asset(String name, int size) {
        JsonObject result = new JsonObject();
        result.addProperty("name", name);
        result.addProperty("size", size);
        result.addProperty("browser_download_url", api.resolve("download/" + name).toString());
        return result;
    }

    private void latest(JsonObject release) {
        responses.put("/repos/test/game/releases/latest", release.toString().getBytes(StandardCharsets.UTF_8));
    }

    private Path actualPayload(String version) throws IOException { return payload(version, null, true); }

    private Path payload(String version, String mode, boolean compatible) throws IOException {
        Path directory = Files.createTempDirectory(temporary, "payload-");
        Path result = directory.resolve("space-invaders-launcher.jar");
        try (JarFile source = new JarFile(System.getProperty("launcher.test.jar"))) {
            Manifest manifest = new Manifest(source.getManifest());
            manifest.getMainAttributes().putValue("Implementation-Version", version);
            if (!compatible) manifest.getMainAttributes().putValue("Launcher-Protocol", "999");
            try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(result), manifest)) {
                var entries = source.entries();
                while (entries.hasMoreElements()) {
                    var entry = entries.nextElement();
                    if (entry.getName().equals("META-INF/MANIFEST.MF")) continue;
                    output.putNextEntry(new JarEntry(entry.getName()));
                    if (entry.getName().equals("launcher/Launcher.class") && mode != null) {
                        Files.copy(fixtureClass, output);
                    } else if (entry.getName().equals("launcher.properties")) {
                        output.write(("repository=test/game\nbundledVersion=" + version + "\n").getBytes(StandardCharsets.UTF_8));
                    } else {
                        try (var input = source.getInputStream(entry)) { input.transferTo(output); }
                    }
                    output.closeEntry();
                }
                if (mode != null) {
                    output.putNextEntry(new JarEntry("probe-mode"));
                    output.write(mode.getBytes(StandardCharsets.UTF_8));
                    output.closeEntry();
                }
            }
        }
        return result;
    }

    private void compileProbe() throws IOException {
        Path source = temporary.resolve("Launcher.java");
        Files.writeString(source, """
                package launcher;
                import java.nio.file.*;
                public class Launcher {
                    public static void main(String[] args) throws Exception {
                        StartupContext context = StartupContext.load();
                        LaunchOptions options = LaunchOptions.parse(context.arguments, "test/game");
                        Path data = options.directory();
                        Files.createDirectories(data);
                        String version = Launcher.class.getPackage().getImplementationVersion();
                        Files.writeString(data.resolve("entered-" + version), Long.toString(ProcessHandle.current().pid()));
                        String mode;
                        try (var input = Launcher.class.getResourceAsStream("/probe-mode")) {
                            mode = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                        }
                        if (mode.equals("fail")) System.exit(7);
                        if (mode.equals("early-exit")) return;
                        if (mode.equals("hang")) Thread.sleep(60000);
                        if (mode.equals("preferences")) {
                            Files.writeString(data.resolve("probe-prereleases"),
                                    Boolean.toString(LauncherPreferences.prereleases(data)));
                        }
                        try (Installation installed = new Installation(data, options.repository())) {
                            context.acknowledge();
                            Files.writeString(data.resolve("probe-directory"), data.toString());
                            Files.writeString(data.resolve("probe-repository"), options.repository());
                            Files.writeString(data.resolve("probe-version"), version);
                            if (mode.equals("running")) while (!Files.exists(data.resolve("stop"))) Thread.sleep(50);
                        }
                        if (mode.equals("operation-failed")) System.exit(7);
                    }
                }
                """);
        Path classes = temporary.resolve("probe-classes");
        Files.createDirectories(classes);
        int code = ToolProvider.getSystemJavaCompiler().run(null, null, null, "--release", "17", "-encoding", "UTF-8",
                "-cp", System.getProperty("launcher.test.jar"), "-d", classes.toString(), source.toString());
        assertEquals(0, code);
        fixtureClass = classes.resolve("launcher/Launcher.class");
    }

    private void writeGame(Path target) throws IOException {
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, "engine.Core");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(target), manifest)) {
            output.putNextEntry(new JarEntry("engine/Core.class"));
            try (var input = getClass().getResourceAsStream("/engine/Core.class")) { input.transferTo(output); }
            output.closeEntry();
        }
    }
}
