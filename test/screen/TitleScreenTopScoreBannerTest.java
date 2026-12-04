package screen;

import audio.AudioManager;
import engine.Core;
import engine.DrawManager;
import engine.GameColors;
import engine.Score;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class TitleScreenTopScoreBannerTest {

    @TempDir
    Path tempDir;

    private String previousStorageDir;
    private boolean previousMute;

    @BeforeEach
    void setUp() {
        previousStorageDir = System.getProperty("invaders.storageDir");
        System.setProperty("invaders.storageDir", tempDir.toString());
        previousMute = AudioManager.isMuted();
        AudioManager.setMuted(true);
    }

    @AfterEach
    void tearDown() {
        if (previousStorageDir == null) {
            System.clearProperty("invaders.storageDir");
        } else {
            System.setProperty("invaders.storageDir", previousStorageDir);
        }
        AudioManager.setMuted(previousMute);
    }

    @Test
    void freshInstallationShowsBundledDefaultTopScore() throws Exception {
        TitleScreen screen = new TitleScreen(448, 520, 60);
        Score expectedTop = Core.getFileManager().loadHighScores().get(0);

        assertNotNull(screen.getTopScore());
        assertEquals(expectedTop.getName(), screen.getTopScore().getName());
        assertEquals(expectedTop.getScore(), screen.getTopScore().getScore());
        assertEquals("TOP SCORE \u00B7 ROB \u00B7 6,500",
            DrawManager.formatTopScoreBanner(screen.getTopScore()));
    }

    @Test
    void existingSavedTopScoreIsDisplayedAndMatchesHighScores() throws Exception {
        List<Score> saved = Arrays.asList(
            new Score("ADA", 12340),
            new Score("ROB", 6500));
        Core.getFileManager().saveHighScores(saved);

        TitleScreen screen = new TitleScreen(448, 520, 60);
        Score highScoreFirst = Core.getFileManager().loadHighScores().get(0);

        assertEquals(highScoreFirst.getName(), screen.getTopScore().getName());
        assertEquals(highScoreFirst.getScore(), screen.getTopScore().getScore());
        assertEquals("TOP SCORE \u00B7 ADA \u00B7 12,340",
            DrawManager.formatTopScoreBanner(screen.getTopScore()));
    }

    @Test
    void returningToMenuReflectsNewTopScoreAfterRun() throws Exception {
        TitleScreen initialScreen = new TitleScreen(448, 520, 60);
        assertEquals("TOP SCORE \u00B7 ROB \u00B7 6,500",
            DrawManager.formatTopScoreBanner(initialScreen.getTopScore()));

        Core.getFileManager().saveHighScores(Arrays.asList(
            new Score("ACE", 15000),
            new Score("ROB", 6500)));

        TitleScreen returnedScreen = new TitleScreen(448, 520, 60);
        returnedScreen.initialize();

        assertEquals("TOP SCORE \u00B7 ACE \u00B7 15,000",
            DrawManager.formatTopScoreBanner(returnedScreen.getTopScore()));
    }

    @Test
    void returningToMenuKeepsTopScoreWhenRunDoesNotBeatFirstPlace() throws Exception {
        Core.getFileManager().saveHighScores(Arrays.asList(
            new Score("ACE", 15000),
            new Score("ROB", 6500)));

        TitleScreen beforeRun = new TitleScreen(448, 520, 60);
        assertEquals("TOP SCORE \u00B7 ACE \u00B7 15,000",
            DrawManager.formatTopScoreBanner(beforeRun.getTopScore()));

        Core.getFileManager().saveHighScores(Arrays.asList(
            new Score("ACE", 15000),
            new Score("NEW", 9000),
            new Score("ROB", 6500)));

        TitleScreen afterRun = new TitleScreen(448, 520, 60);
        afterRun.initialize();

        assertEquals("TOP SCORE \u00B7 ACE \u00B7 15,000",
            DrawManager.formatTopScoreBanner(afterRun.getTopScore()));
    }

    @Test
    void formattingUsesCommaThousandsSeparatorRegardlessOfLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("es-ES"));
            assertEquals("TOP SCORE \u00B7 PLAYER \u00B7 12,340",
                DrawManager.formatTopScoreBanner(new Score("PLAYER", 12340)));
            assertNull(DrawManager.formatTopScoreBanner(null));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void bannerRendersBetweenTitleAndInstructionsWithoutBreakingMenuHitAreas() throws Exception {
        TitleScreen screen = new TitleScreen(448, 520, 60);
        DrawManager drawManager = Core.getDrawManager();

        drawManager.initDrawing(screen);
        try {
            drawManager.drawTitle(screen);
            drawManager.drawTopScoreBanner(screen, screen.getTopScore());
            drawManager.drawMenu(screen, 0);

            assertTrue(hasColor(0, 195, screen.getWidth(), 30, GameColors.ICON_SCORE),
                "Top score banner should render in the gap below the title");
            assertEquals(0, drawManager.getMenuOptionAt(screen, screen.getWidth() / 2, 295));
        } finally {
            drawManager.completeDrawing(screen);
        }
    }

    private boolean hasColor(final int x, final int y, final int width,
                             final int height, final Color color) throws Exception {
        Field field = DrawManager.class.getDeclaredField("backBuffer");
        field.setAccessible(true);
        BufferedImage image = (BufferedImage) field.get(null);
        for (int px = x; px < x + width; px++) {
            for (int py = y; py < y + height; py++) {
                if (image.getRGB(px, py) == color.getRGB()) {
                    return true;
                }
            }
        }
        return false;
    }
}
