package launcher;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LauncherPreferencesTest {
    @TempDir Path directory;

    @Test void missingPreferencesUseTheStableChannel() {
        assertFalse(LauncherPreferences.prereleases(directory));
    }

    @ParameterizedTest @ValueSource(strings = {
            "prereleases=\\uQQQQ\n", "prereleases=\\u12", "note=\\uQQQQ\nprereleases=true\n"
    })
    void malformedPreferencesUseTheStableChannelAndCanBeCorrected(String contents) throws Exception {
        Path settings = directory.resolve("settings.properties");
        Files.writeString(settings, contents);
        assertFalse(LauncherPreferences.prereleases(directory));
        assertEquals(contents, Files.readString(settings));
        Files.writeString(settings, "prereleases=true\n");
        assertTrue(LauncherPreferences.prereleases(directory));
        Files.writeString(settings, "prereleases=false\n");
        assertFalse(LauncherPreferences.prereleases(directory));
    }

    @Test void oversizedPreferencesUseTheStableChannel() throws Exception {
        Files.writeString(directory.resolve("settings.properties"), "prereleases=true\n#" + "x".repeat(1024 * 1024));
        assertFalse(LauncherPreferences.prereleases(directory));
    }

    @Test void unreadablePreferencesUseTheStableChannel() throws Exception {
        Files.createDirectory(directory.resolve("settings.properties"));
        assertFalse(LauncherPreferences.prereleases(directory));
    }
}
