package screen;

import engine.Core;
import engine.Cooldown;
import engine.InputManager;
import java.awt.Canvas;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.lang.reflect.Field;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MenuSelectionTest {
    private final Canvas inputSource = new Canvas();
    private InputManager input;
    private MenuSelection selection;

    @BeforeEach
    void setUp() {
        input = Core.getInputManager();
        releaseInput();
        selection = new MenuSelection(3, 0);
    }

    @AfterEach
    void cleanUp() {
        releaseInput();
    }

    @Test
    void wrapsAndProcessesOnlyOneDirectionPerFrame() throws Exception {
        key(KeyEvent.VK_UP, true);
        key(KeyEvent.VK_DOWN, true);

        assertEquals(MenuSelection.Result.MOVED, process(-1));
        assertEquals(2, selection.getSelectedIndex());

        key(KeyEvent.VK_UP, false);
        key(KeyEvent.VK_DOWN, false);
        key(KeyEvent.VK_S, true);
        assertEquals(MenuSelection.Result.MOVED, process(-1));
        assertEquals(0, selection.getSelectedIndex());
        key(KeyEvent.VK_S, false);
        key(KeyEvent.VK_W, true);
        assertEquals(MenuSelection.Result.MOVED, process(-1));
        assertEquals(2, selection.getSelectedIndex());
    }

    @Test
    void acceptsSpaceEnterAndEscape() throws Exception {
        key(KeyEvent.VK_SPACE, true);
        assertEquals(MenuSelection.Result.CONFIRMED, process(-1));
        key(KeyEvent.VK_SPACE, false);

        key(KeyEvent.VK_ENTER, true);
        assertEquals(MenuSelection.Result.CONFIRMED, process(-1));
        key(KeyEvent.VK_ENTER, false);

        key(KeyEvent.VK_ESCAPE, true);
        assertEquals(MenuSelection.Result.BACK, process(-1));
    }

    @ParameterizedTest
    @ValueSource(ints = { KeyEvent.VK_SPACE, KeyEvent.VK_ENTER })
    void confirmOnPressRequiresAReleaseBeforeConfirmingAgain(int code) throws Exception {
        selection = new MenuSelection(3, 0, true);
        assertEquals(MenuSelection.Result.NOTHING, process(-1));

        key(code, true);
        assertEquals(MenuSelection.Result.CONFIRMED, process(-1));
        assertEquals(MenuSelection.Result.NOTHING, process(-1));

        key(code, false);
        assertEquals(MenuSelection.Result.NOTHING, process(-1));
        key(code, true);
        assertEquals(MenuSelection.Result.CONFIRMED, process(-1));
    }

    @Test
    void hoverChangesSelectionOnceWithoutOverridingLaterKeyboardInput()
            throws Exception {
        assertEquals(MenuSelection.Result.MOVED, process(2));
        assertEquals(2, selection.getSelectedIndex());

        key(KeyEvent.VK_DOWN, true);
        assertEquals(MenuSelection.Result.MOVED, process(2));
        assertEquals(0, selection.getSelectedIndex());
    }

    @Test
    void clickTakesPriorityOverKeyboardAndHeldClickDoesNotRepeat()
            throws Exception {
        process(-1);
        key(KeyEvent.VK_DOWN, true);
        input.mouseMoved(mouse(MouseEvent.MOUSE_MOVED, 1));
        input.mousePressed(mouse(MouseEvent.MOUSE_PRESSED, 1));

        assertEquals(MenuSelection.Result.CONFIRMED, process(1));
        assertEquals(1, selection.getSelectedIndex());
        assertEquals(MenuSelection.Result.NOTHING, selection.processInput(
                input, Core.getCooldown(0), 1, true));
        assertEquals(1, selection.getSelectedIndex());
    }

    @Test
    void inputDelayBlocksKeyboardActions() throws Exception {
        Cooldown inputDelay = Core.getCooldown(10_000);
        inputDelay.reset();
        key(KeyEvent.VK_ENTER, true);

        finishCooldown();
        assertEquals(MenuSelection.Result.NOTHING,
                selection.processInput(input, inputDelay, -1, true));
        assertEquals(0, selection.getSelectedIndex());
    }

    private MenuSelection.Result process(final int hoveredOption)
            throws Exception {
        finishCooldown();
        return selection.processInput(input, Core.getCooldown(0),
                hoveredOption, true);
    }

    private void finishCooldown() throws Exception {
        Field cooldownField = MenuSelection.class.getDeclaredField("selectionCooldown");
        cooldownField.setAccessible(true);
        Object cooldown = cooldownField.get(selection);
        Field timeField = Cooldown.class.getDeclaredField("time");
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
                100, y, 1, false, MouseEvent.BUTTON1);
    }

    private void releaseInput() {
        if (input == null)
            input = Core.getInputManager();
        for (int code = 0; code < 256; code++)
            key(code, false);
        input.mouseReleased(mouse(MouseEvent.MOUSE_RELEASED, -1));
        input.mouseExited(mouse(MouseEvent.MOUSE_EXITED, -1));
    }
}
