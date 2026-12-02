package launcher;

import java.io.IOException;
import java.nio.file.Path;

/** Optional preferences shared by bootstrap channel selection and the launcher window. */
final class LauncherPreferences {
    private LauncherPreferences() { }

    static boolean prereleases(Path directory) {
        try {
            return Boolean.parseBoolean(LauncherCache.properties(directory.resolve("settings.properties"))
                    .getProperty("prereleases"));
        } catch (IOException e) { return false; }
    }
}
