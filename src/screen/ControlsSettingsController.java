package screen;

import java.awt.event.KeyEvent;

import audio.AudioManager;
import engine.ControlsConfig;
import engine.Cooldown;
import engine.DrawManager;
import engine.InputManager;

/**
 * Shared state, input handling, and rendering for controls settings.
 * Used by both {@link ControlsSettingsScreen} and the in-game {@link PauseMenu}.
 */
final class ControlsSettingsController {

    static final int BACK_OPTION = ControlsConfig.ACTION_COUNT;
    static final int OPTION_COUNT = BACK_OPTION + 1;

    private final MenuSelection menuSelection;
    private boolean waitingForKey;
    private boolean waitingForKeyRelease;
    private boolean keyConflict;
    private int capturedKeyCode;

    ControlsSettingsController() {
        this(new MenuSelection(OPTION_COUNT, ControlsConfig.LEFT));
    }

    ControlsSettingsController(final MenuSelection menuSelection) {
        this.menuSelection = menuSelection;
        this.waitingForKey = false;
        this.waitingForKeyRelease = false;
        this.keyConflict = false;
        this.capturedKeyCode = KeyEvent.VK_UNDEFINED;
    }

    /**
     * Processes one frame of controls settings input.
     *
     * @return True if the user requested to leave the controls settings view.
     */
    boolean update(final Screen screen, final DrawManager drawManager,
            final InputManager inputManager, final Cooldown inputDelay) {
        boolean acceptMenuInput = !this.waitingForKey
                && !this.waitingForKeyRelease;
        int hoveredOption = acceptMenuInput
                ? drawManager.getControlsSettingsOptionAt(screen,
                        this.menuSelection.getSelectedIndex(), this.waitingForKey,
                        inputManager.getMouseX(), inputManager.getMouseY())
                : -1;
        MenuSelection.Result result = this.menuSelection.processInput(
                inputManager, inputDelay, hoveredOption, acceptMenuInput);

        if (this.waitingForKey) {
            captureKey(inputManager);
            return false;
        }

        // Do not let the newly assigned key also move the menu selection.
        if (this.waitingForKeyRelease) {
            if (!inputManager.isKeyDown(this.capturedKeyCode)) {
                this.waitingForKeyRelease = false;
            }
            return false;
        }

        if (result == MenuSelection.Result.MOVED) {
            this.keyConflict = false;
            AudioManager.playSFX(MenuSelection.MENU_MOVE_SOUND);
        } else if (result == MenuSelection.Result.CONFIRMED) {
            return confirmSelectedOption(inputManager);
        } else if (result == MenuSelection.Result.BACK) {
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
            return true;
        }

        return false;
    }

    boolean isWaitingForKey() {
        return this.waitingForKey;
    }

    void draw(final Screen screen, final DrawManager drawManager) {
        drawManager.drawControlsSettings(screen, this.menuSelection.getSelectedIndex(),
                this.waitingForKey, this.keyConflict);
    }

    MenuSelection getMenuSelection() {
        return this.menuSelection;
    }

    private boolean confirmSelectedOption(final InputManager inputManager) {
        this.keyConflict = false;
        if (this.menuSelection.getSelectedIndex() == BACK_OPTION) {
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
            this.menuSelection.resetCooldown();
            return true;
        }
        inputManager.clearLastPressedKey();
        this.waitingForKey = true;
        this.menuSelection.resetCooldown();
        return false;
    }

    private void captureKey(final InputManager inputManager) {
        int keyCode = inputManager.consumeLastPressedKey();

        if (keyCode == KeyEvent.VK_UNDEFINED) {
            return;
        }

        this.waitingForKey = false;
        this.capturedKeyCode = keyCode;
        this.waitingForKeyRelease = inputManager.isKeyDown(keyCode);
        this.menuSelection.resetCooldown();

        if (keyCode == KeyEvent.VK_ESCAPE) {
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
            return;
        }
        this.keyConflict = !ControlsConfig.setKey(this.menuSelection.getSelectedIndex(), keyCode);
        AudioManager.playSFX(this.keyConflict
                ? MenuSelection.MENU_BACK_SOUND : MenuSelection.MENU_SELECT_SOUND);
    }
}
