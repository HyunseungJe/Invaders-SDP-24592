package screen;

import java.awt.event.KeyEvent;

import audio.AudioManager;
import engine.ControlsConfig;

public class ControlsSettingsScreen extends Screen {

    private static final int BACK_OPTION = ControlsConfig.ACTION_COUNT;

    private final MenuSelection menuSelection;
    private boolean waitingForKey;
    private boolean waitingForKeyRelease;
    private boolean keyConflict;
    private int capturedKeyCode;

    public ControlsSettingsScreen(final int width, final int height,
            final int fps) {
        super(width, height, fps);
        this.nextDestination = Destination.SETTINGS;
        this.menuSelection = new MenuSelection(BACK_OPTION + 1, ControlsConfig.LEFT);
        this.waitingForKey = false;
        this.waitingForKeyRelease = false;
        this.capturedKeyCode = KeyEvent.VK_UNDEFINED;
    }

    @Override
    protected void update() {
        super.update();
        boolean acceptMenuInput = !this.waitingForKey
                && !this.waitingForKeyRelease;
        int hoveredOption = acceptMenuInput
                ? drawManager.getControlsSettingsOptionAt(this,
                        this.menuSelection.getSelectedIndex(), this.waitingForKey,
                        inputManager.getMouseX(), inputManager.getMouseY())
                : -1;
        MenuSelection.Result result = this.menuSelection.processInput(
                inputManager, inputDelay, hoveredOption, acceptMenuInput);

        if (this.waitingForKey) {
            captureKey();
            draw();
            return;
        }

        // Do not let the newly assigned key also move the menu selection.
        if (this.waitingForKeyRelease) {
            if (inputManager.isKeyDown(this.capturedKeyCode)) {
                draw();
                return;
            }
            this.waitingForKeyRelease = false;
            draw();
            return;
        }

        if (result == MenuSelection.Result.MOVED) {
            this.keyConflict = false;
            AudioManager.playSFX(MenuSelection.MENU_MOVE_SOUND);
        } else if (result == MenuSelection.Result.CONFIRMED) {
            confirmSelectedOption();
        } else if (result == MenuSelection.Result.BACK) {
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
            this.nextDestination = Destination.SETTINGS;
            this.isRunning = false;
        }

        draw();
    }

    /**
     * Turns off the global mute key while a new key is being captured,
     * so pressing M to assign it does not also toggle mute.
     *
     * @return False while waiting for a new key, otherwise true.
     */
    @Override
    protected boolean usesGlobalMuteKey() {
        return !this.waitingForKey;
    }

    /**
     * Goes back on the Back option, or waits for a new key on the others.
     */
    private void confirmSelectedOption() {
        this.keyConflict = false;
        if (this.menuSelection.getSelectedIndex() == BACK_OPTION) {
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
            this.nextDestination = Destination.SETTINGS;
            this.isRunning = false;
        } else {
            inputManager.clearLastPressedKey();
            this.waitingForKey = true;
        }
        this.menuSelection.resetCooldown();
    }

    private void captureKey() {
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

    private void draw() {
        drawManager.initDrawing(this);
        drawManager.drawControlsSettings(this, this.menuSelection.getSelectedIndex(),
                this.waitingForKey, this.keyConflict);
        drawManager.completeDrawing(this);
    }
}
