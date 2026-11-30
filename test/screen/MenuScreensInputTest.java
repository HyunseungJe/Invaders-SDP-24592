package screen;

import audio.AudioManager;
import engine.Core;
import engine.InputManager;
import java.awt.Canvas;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.lang.reflect.Field;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertEquals;

class MenuScreensInputTest {
    private final Canvas inputSource = new Canvas();
    private final InputManager input = Core.getInputManager();
    private boolean previousMute;

    @BeforeEach
    void setUp() {
        previousMute = AudioManager.isMuted();
        AudioManager.setMuted(true);
        releaseInput();
    }

    @AfterEach
    void cleanUp() {
        releaseInput();
        AudioManager.setMuted(previousMute);
    }

    @Test
    void gameModeMouseSelectsAndConfirmsBack() {
        GameModeScreen screen = new GameModeScreen(448, 520, 60);
        prepare(screen);
        screen.update();
        int y = optionY(screen, 1, true);
        input.mouseMoved(mouse(MouseEvent.MOUSE_MOVED, y));
        screen.update();
        assertEquals(1, screen.getSelectedGameMode());

        input.mousePressed(mouse(MouseEvent.MOUSE_PRESSED, y));
        screen.update();
        assertFalse(screen.isRunning);
        assertSame(Destination.TITLE, screen.nextDestination);
    }

    @Test
    void gameModeAcceptsEnterForCampaign() throws Exception {
        GameModeScreen screen = new GameModeScreen(448, 520, 60);
        prepare(screen);
        screen.update();
        key(KeyEvent.VK_ENTER, true);
        ready(screen);
        screen.update();

        assertFalse(screen.isRunning);
        assertSame(Destination.CAMPAIGN, screen.nextDestination);
    }

    @Test
    void hangarMouseSelectsAndConfirmsCustomization() {
        HangarMenuScreen screen = new HangarMenuScreen(448, 520, 60);
        prepare(screen);
        screen.update();
        int y = optionY(screen, 1, false);
        input.mouseMoved(mouse(MouseEvent.MOUSE_MOVED, y));
        screen.update();

        input.mousePressed(mouse(MouseEvent.MOUSE_PRESSED, y));
        screen.update();
        assertFalse(screen.isRunning);
        assertSame(Destination.SHIP_CUSTOMIZATION, screen.nextDestination);
    }

    @Test
    void hangarEscapeGoesBackToTitle() throws Exception {
        HangarMenuScreen screen = new HangarMenuScreen(448, 520, 60);
        prepare(screen);
        screen.update();
        key(KeyEvent.VK_ESCAPE, true);
        ready(screen);
        screen.update();

        assertFalse(screen.isRunning);
        assertSame(Destination.TITLE, screen.nextDestination);
    }

    private void prepare(final Screen screen) {
        screen.inputDelay = Core.getCooldown(0);
        screen.isRunning = true;
    }

    private int optionY(final Screen screen, final int option,
            final boolean gameMode) {
        for (int y = 0; y < screen.getHeight(); y++) {
            int hovered = gameMode
                    ? Core.getDrawManager().getGameModeMenuOptionAt(
                            screen, screen.getWidth() / 2, y)
                    : Core.getDrawManager().getHangarMenuOptionAt(
                            screen, screen.getWidth() / 2, y);
            if (hovered == option)
                return y;
        }
        throw new AssertionError("Menu option has no hit area: " + option);
    }

    private void ready(final Screen screen) throws Exception {
        Field selectionField = screen.getClass().getDeclaredField("menuSelection");
        selectionField.setAccessible(true);
        Object selection = selectionField.get(screen);
        Field cooldownField = selection.getClass().getDeclaredField("selectionCooldown");
        cooldownField.setAccessible(true);
        Object cooldown = cooldownField.get(selection);
        Field timeField = cooldown.getClass().getDeclaredField("time");
        timeField.setAccessible(true);
        timeField.setLong(cooldown, 0);
    }

    private void key(final int code, final boolean pressed) {
        KeyEvent event = new KeyEvent(inputSource,
                pressed ? KeyEvent.KEY_PRESSED : KeyEvent.KEY_RELEASED,
                System.currentTimeMillis(), 0, code, KeyEvent.CHAR_UNDEFINED);
        if (pressed)
            input.keyPressed(event);
        else
            input.keyReleased(event);
    }

    private MouseEvent mouse(final int id, final int y) {
        return new MouseEvent(inputSource, id, System.currentTimeMillis(), 0,
                224, y, 1, false, MouseEvent.BUTTON1);
    }

    private void releaseInput() {
        for (int code = 0; code < 256; code++)
            key(code, false);
        input.mouseReleased(mouse(MouseEvent.MOUSE_RELEASED, -1));
        input.mouseExited(mouse(MouseEvent.MOUSE_EXITED, -1));
        input.clearLastPressedKey();
    }

}
