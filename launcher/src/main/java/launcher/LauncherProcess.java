package launcher;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** Starts a payload directly, so a downloaded JAR never re-enters its own bootstrap. */
final class LauncherProcess implements AutoCloseable {
    private final Process process;
    private final StartupContext context;

    LauncherProcess(LauncherCache.Version launcher, StartupContext context, boolean console) throws IOException {
        this.context = context;
        Path work = context.file.getParent();
        boolean windows = System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows");
        Path java = Path.of(System.getProperty("java.home"), "bin", windows && !console ? "javaw.exe" : windows ? "java.exe" : "java");
        ProcessBuilder builder = new ProcessBuilder(List.of(java.toString(), "-Dfile.encoding=UTF-8",
                "-D" + StartupContext.PROPERTY + "=" + context.file.getFileName(), "-cp",
                work.relativize(launcher.jar()).toString(), "launcher.Launcher"));
        builder.directory(work.toFile());
        if (console) builder.inheritIO();
        else {
            builder.redirectErrorStream(true);
            builder.redirectOutput(ProcessBuilder.Redirect.appendTo(work.resolve("launcher.log").toFile()));
        }
        process = builder.start();
    }

    boolean awaitStartup(Duration timeout) throws IOException, InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (!context.ready() && process.isAlive() && System.nanoTime() < deadline) {
            process.waitFor(50, TimeUnit.MILLISECONDS);
        }
        return context.ready();
    }

    int awaitExit() throws InterruptedException { return process.waitFor(); }

    @Override public void close() throws IOException {
        if (process.isAlive()) {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
            try {
                if (!process.waitFor(5, TimeUnit.SECONDS)) throw new IOException("The launcher process did not stop.");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted while closing the launcher process.", e);
            }
        }
    }
}
