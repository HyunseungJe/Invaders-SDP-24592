package screen;

import audio.AudioControls;
import audio.AudioManager;
import engine.ControlsConfig;
import engine.Core;
import engine.GameSettings;
import engine.GameState;
import engine.InputManager;
import entity.item.ClusterGrenadeItem;
import item.ItemSlots;
import java.awt.Canvas;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.lang.reflect.Field;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SettingsMenuInputTest {
    private final Canvas inputSource = new Canvas();
    private final InputManager input = Core.getInputManager();
    private int previousLeftKey;
    private int previousRightKey;
    private int previousFireKey;
    private int previousBGMVolume;
    private int savedBGMVolume;
    private boolean previousMute;

    @BeforeEach
    void setUp() {
        previousLeftKey = ControlsConfig.getKey(ControlsConfig.LEFT);
        previousRightKey = ControlsConfig.getKey(ControlsConfig.RIGHT);
        previousFireKey = ControlsConfig.getKey(ControlsConfig.FIRE);
        previousBGMVolume = AudioManager.getBGMVolume();
        savedBGMVolume = AudioControls.loadBGMVolume();
        previousMute = AudioManager.isMuted();
        AudioManager.setMuted(true);
        ControlsConfig.setKey(ControlsConfig.RIGHT, KeyEvent.VK_RIGHT);
        ControlsConfig.setKey(ControlsConfig.FIRE, KeyEvent.VK_SPACE);
        releaseInput();
    }

    @AfterEach
    void cleanUp() {
        releaseInput();
        ControlsConfig.setKey(ControlsConfig.LEFT, previousLeftKey);
        ControlsConfig.setKey(ControlsConfig.RIGHT, previousRightKey);
        ControlsConfig.setKey(ControlsConfig.FIRE, previousFireKey);
        AudioManager.setBGMVolume(savedBGMVolume);
        AudioControls.saveBGMVolume();
        AudioManager.setBGMVolume(previousBGMVolume);
        AudioManager.setMuted(previousMute);
    }

    @Test
    void capturedMovementKeyRebindsWithoutMovingTheMenu() throws Exception {
        ControlsSettingsScreen screen = new ControlsSettingsScreen(448, 520, 60);
        screen.inputDelay = Core.getCooldown(0);
        screen.update();

        key(KeyEvent.VK_SPACE, true);
        ready(screen);
        screen.update();
        key(KeyEvent.VK_SPACE, false);
        screen.update();

        key(KeyEvent.VK_DOWN, true);
        screen.update();
        assertEquals(KeyEvent.VK_DOWN, ControlsConfig.getKey(ControlsConfig.LEFT));
        screen.update();
        key(KeyEvent.VK_DOWN, false);
        screen.update();
        assertEquals(0, selectedIndex(screen));
    }

    @Test
    void itemKeysRejectDuplicatesAndDriveGameplayAfterRebinding() throws Exception {
        int previousSwitch = ControlsConfig.getKey(ControlsConfig.SWITCH_SLOT);
        int previousUse = ControlsConfig.getKey(ControlsConfig.USE_ITEM);
        ControlsSettingsScreen settings = new ControlsSettingsScreen(448, 520, 60);
        settings.inputDelay = Core.getCooldown(0);
        settings.update();

        try {
            for (int row = 0; row < ControlsConfig.SWITCH_SLOT; row++)
                tapOptionKey(settings, KeyEvent.VK_DOWN);
            assertEquals(ControlsConfig.SWITCH_SLOT, selectedIndex(settings));

            tapOptionKey(settings, KeyEvent.VK_ENTER);
            tapOptionKey(settings, ControlsConfig.getKey(ControlsConfig.FIRE));
            assertEquals(previousSwitch, ControlsConfig.getKey(ControlsConfig.SWITCH_SLOT));

            int switchKey = firstUnusedLetter();
            tapOptionKey(settings, KeyEvent.VK_ENTER);
            tapOptionKey(settings, switchKey);
            assertEquals(switchKey, ControlsConfig.getKey(ControlsConfig.SWITCH_SLOT));

            tapOptionKey(settings, KeyEvent.VK_DOWN);
            assertEquals(ControlsConfig.USE_ITEM, selectedIndex(settings));
            tapOptionKey(settings, KeyEvent.VK_ENTER);
            tapOptionKey(settings, switchKey);
            assertEquals(previousUse, ControlsConfig.getKey(ControlsConfig.USE_ITEM));

            int useKey = firstUnusedLetter();
            tapOptionKey(settings, KeyEvent.VK_ENTER);
            tapOptionKey(settings, useKey);
            assertEquals(useKey, ControlsConfig.getKey(ControlsConfig.USE_ITEM));

            GameState state = new GameState(1, 0, 3, 0, 0);
            ItemSlots slots = state.getItemSlots();
            slots.onItemPickedUp(new ClusterGrenadeItem(0, 0));
            slots.onItemPickedUp(new ClusterGrenadeItem(0, 0));
            GameScreen game = GameScreenFixtures.gameScreen(state,
                    new GameSettings(5, 4, 60, 2000), false, 448, 520, 60);
            game.initialize();
            game.inputDelay = Core.getCooldown(0);

            key(switchKey, true);
            game.update();
            game.update();
            assertEquals(1, slots.getSelectedIndex());
            key(switchKey, false);
            game.update();

            key(useKey, true);
            game.update();
            assertNull(slots.getItem(1));
        } finally {
            releaseInput();
            ControlsConfig.setKey(ControlsConfig.USE_ITEM, previousUse);
            ControlsConfig.setKey(ControlsConfig.SWITCH_SLOT, previousSwitch);
        }
    }

    @Test
    void audioMenuAdjustsVolumeWithTheRightArrow() throws Exception {
        AudioControlScreen screen = new AudioControlScreen(448, 520, 60);
        screen.inputDelay = Core.getCooldown(0);
        screen.update();

        key(KeyEvent.VK_RIGHT, true);
        ready(screen);
        screen.update();

        assertEquals(Math.min(100, previousBGMVolume + 5),
                AudioManager.getBGMVolume());
    }

    private void tapOptionKey(final ControlsSettingsScreen screen, final int code)
            throws Exception {
        ready(screen);
        key(code, true);
        screen.update();
        key(code, false);
        screen.update();
    }

    private int firstUnusedLetter() {
        int code = KeyEvent.VK_A;
        while (ControlsConfig.isKeyAssigned(code))
            code++;
        return code;
    }

    private int selectedIndex(final Screen screen) throws Exception {
        Field selectionField = screen.getClass().getDeclaredField("menuSelection");
        selectionField.setAccessible(true);
        Object selection = selectionField.get(screen);
        return (Integer) selection.getClass().getDeclaredMethod("getSelectedIndex")
                .invoke(selection);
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

    private MouseEvent mouse(final int id) {
        return new MouseEvent(inputSource, id, System.currentTimeMillis(), 0,
                -1, -1, 1, false, MouseEvent.BUTTON1);
    }

    private void releaseInput() {
        for (int code = 0; code < 256; code++)
            key(code, false);
        input.mouseReleased(mouse(MouseEvent.MOUSE_RELEASED));
        input.mouseExited(mouse(MouseEvent.MOUSE_EXITED));
        input.clearLastPressedKey();
    }
}
