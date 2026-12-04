package screen;

import java.awt.event.KeyEvent;

import audio.AudioManager;
import engine.Cooldown;
import engine.Core;
import engine.DrawManager;
import engine.InputManager;

/**
 * In-game pause menu controller for Campaign stages.
 * Supports Resume, Settings (Audio and Controls), and Give Up with confirmation.
 */
final class PauseMenu {

    enum View {
        ROOT,
        SETTINGS,
        AUDIO,
        CONTROLS,
        CONFIRM_GIVE_UP
    }

    enum Action {
        NONE,
        RESUME,
        GIVE_UP
    }

    static final int RESUME_OPTION = 0;
    static final int SETTINGS_OPTION = 1;
    static final int GIVE_UP_OPTION = 2;
    private static final int ROOT_OPTION_COUNT = 3;

    static final int AUDIO_OPTION = 0;
    static final int CONTROLS_OPTION = 1;
    static final int SETTINGS_BACK_OPTION = 2;
    private static final int SETTINGS_OPTION_COUNT = 3;

    static final int CANCEL_GIVE_UP_OPTION = 0;
    static final int CONFIRM_GIVE_UP_OPTION = 1;
    private static final int CONFIRM_OPTION_COUNT = 2;

    private final Cooldown menuInputDelay;
    private View view;
    private MenuSelection rootSelection;
    private MenuSelection settingsSelection;
    private MenuSelection confirmSelection;
    private AudioSettingsController audioController;
    private ControlsSettingsController controlsController;
    private boolean waitingForEscapeRelease;
    private boolean waitingForConfirmRelease;

    PauseMenu() {
        this.menuInputDelay = Core.getCooldown(0);
        this.view = View.ROOT;
        this.rootSelection = new MenuSelection(ROOT_OPTION_COUNT, RESUME_OPTION);
        this.settingsSelection = new MenuSelection(SETTINGS_OPTION_COUNT, AUDIO_OPTION);
        this.confirmSelection = new MenuSelection(CONFIRM_OPTION_COUNT, CANCEL_GIVE_UP_OPTION);
        this.audioController = new AudioSettingsController();
        this.controlsController = new ControlsSettingsController();
    }

    /** Opens the pause menu at its root view with Resume selected. */
    void open(final InputManager inputManager) {
        this.view = View.ROOT;
        this.rootSelection = new MenuSelection(ROOT_OPTION_COUNT, RESUME_OPTION);
        captureTransitionKeys(inputManager);
    }

    Action update(final Screen screen, final DrawManager drawManager,
            final InputManager inputManager) {
        if (this.waitingForEscapeRelease) {
            if (inputManager.isKeyDown(KeyEvent.VK_ESCAPE)) {
                return Action.NONE;
            }
            this.waitingForEscapeRelease = false;
        }
        if (this.waitingForConfirmRelease) {
            if (isConfirmKeyDown(inputManager)) {
                return Action.NONE;
            }
            this.waitingForConfirmRelease = false;
        }

        switch (this.view) {
        case ROOT:
            return updateRoot(screen, drawManager, inputManager);
        case SETTINGS:
            updateSettings(screen, drawManager, inputManager);
            return Action.NONE;
        case AUDIO:
            if (this.audioController.update(screen, drawManager, inputManager,
                    this.menuInputDelay)) {
                returnToSettings(inputManager);
            }
            return Action.NONE;
        case CONTROLS:
            if (this.controlsController.update(screen, drawManager, inputManager,
                    this.menuInputDelay)) {
                returnToSettings(inputManager);
            }
            return Action.NONE;
        case CONFIRM_GIVE_UP:
            return updateGiveUpConfirm(screen, drawManager, inputManager);
        default:
            return Action.NONE;
        }
    }

    void draw(final Screen screen, final DrawManager drawManager) {
        drawManager.drawPauseOverlay(screen);
        switch (this.view) {
        case ROOT:
            drawManager.drawPauseMenu(screen, this.rootSelection.getSelectedIndex());
            break;
        case SETTINGS:
            drawManager.drawPauseSettingsMenu(screen,
                    this.settingsSelection.getSelectedIndex());
            break;
        case AUDIO:
            this.audioController.draw(screen, drawManager);
            break;
        case CONTROLS:
            this.controlsController.draw(screen, drawManager);
            break;
        case CONFIRM_GIVE_UP:
            drawManager.drawGiveUpConfirmMenu(screen,
                    this.confirmSelection.getSelectedIndex());
            break;
        default:
            break;
        }
    }

    boolean usesGlobalMuteKey() {
        if (this.view == View.AUDIO) {
            return false;
        }
        if (this.view == View.CONTROLS) {
            return !this.controlsController.isWaitingForKey();
        }
        return true;
    }

    View getView() {
        return this.view;
    }

    MenuSelection getActiveSelection() {
        switch (this.view) {
        case ROOT:
            return this.rootSelection;
        case SETTINGS:
            return this.settingsSelection;
        case AUDIO:
            return this.audioController.getMenuSelection();
        case CONTROLS:
            return this.controlsController.getMenuSelection();
        case CONFIRM_GIVE_UP:
            return this.confirmSelection;
        default:
            return this.rootSelection;
        }
    }

    private Action updateRoot(final Screen screen, final DrawManager drawManager,
            final InputManager inputManager) {
        int hoveredOption = drawManager.getPauseMenuOptionAt(screen,
                inputManager.getMouseX(), inputManager.getMouseY());
        MenuSelection.Result result = this.rootSelection.processInput(
                inputManager, this.menuInputDelay, hoveredOption, true);

        if (result == MenuSelection.Result.MOVED) {
            AudioManager.playSFX(MenuSelection.MENU_MOVE_SOUND);
        } else if (result == MenuSelection.Result.CONFIRMED) {
            switch (this.rootSelection.getSelectedIndex()) {
            case RESUME_OPTION:
                AudioManager.playSFX(MenuSelection.MENU_SELECT_SOUND);
                return Action.RESUME;
            case SETTINGS_OPTION:
                AudioManager.playSFX(MenuSelection.MENU_SELECT_SOUND);
                openSettings(inputManager);
                break;
            case GIVE_UP_OPTION:
                AudioManager.playSFX(MenuSelection.MENU_SELECT_SOUND);
                openGiveUpConfirm(inputManager);
                break;
            default:
                break;
            }
        } else if (result == MenuSelection.Result.BACK) {
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
            return Action.RESUME;
        }
        return Action.NONE;
    }

    private void updateSettings(final Screen screen, final DrawManager drawManager,
            final InputManager inputManager) {
        int hoveredOption = drawManager.getPauseSettingsOptionAt(screen,
                inputManager.getMouseX(), inputManager.getMouseY());
        MenuSelection.Result result = this.settingsSelection.processInput(
                inputManager, this.menuInputDelay, hoveredOption, true);

        if (result == MenuSelection.Result.MOVED) {
            AudioManager.playSFX(MenuSelection.MENU_MOVE_SOUND);
        } else if (result == MenuSelection.Result.CONFIRMED) {
            switch (this.settingsSelection.getSelectedIndex()) {
            case AUDIO_OPTION:
                AudioManager.playSFX(MenuSelection.MENU_SELECT_SOUND);
                openAudio(inputManager);
                break;
            case CONTROLS_OPTION:
                AudioManager.playSFX(MenuSelection.MENU_SELECT_SOUND);
                openControls(inputManager);
                break;
            case SETTINGS_BACK_OPTION:
            default:
                AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
                returnToRoot(inputManager);
                break;
            }
        } else if (result == MenuSelection.Result.BACK) {
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
            returnToRoot(inputManager);
        }
    }

    private Action updateGiveUpConfirm(final Screen screen,
            final DrawManager drawManager, final InputManager inputManager) {
        int hoveredOption = drawManager.getGiveUpConfirmOptionAt(screen,
                inputManager.getMouseX(), inputManager.getMouseY());
        MenuSelection.Result result = this.confirmSelection.processInput(
                inputManager, this.menuInputDelay, hoveredOption, true);

        if (result == MenuSelection.Result.MOVED) {
            AudioManager.playSFX(MenuSelection.MENU_MOVE_SOUND);
        } else if (result == MenuSelection.Result.CONFIRMED) {
            if (this.confirmSelection.getSelectedIndex() == CONFIRM_GIVE_UP_OPTION) {
                AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
                return Action.GIVE_UP;
            }
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
            returnToRoot(inputManager);
        } else if (result == MenuSelection.Result.BACK) {
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
            returnToRoot(inputManager);
        }
        return Action.NONE;
    }

    private void openSettings(final InputManager inputManager) {
        this.view = View.SETTINGS;
        this.settingsSelection = new MenuSelection(SETTINGS_OPTION_COUNT, AUDIO_OPTION);
        captureTransitionKeys(inputManager);
    }

    private void openAudio(final InputManager inputManager) {
        this.view = View.AUDIO;
        this.audioController = new AudioSettingsController();
        captureTransitionKeys(inputManager);
    }

    private void openControls(final InputManager inputManager) {
        this.view = View.CONTROLS;
        this.controlsController = new ControlsSettingsController();
        captureTransitionKeys(inputManager);
    }

    private void openGiveUpConfirm(final InputManager inputManager) {
        this.view = View.CONFIRM_GIVE_UP;
        this.confirmSelection = new MenuSelection(CONFIRM_OPTION_COUNT, CANCEL_GIVE_UP_OPTION);
        captureTransitionKeys(inputManager);
    }

    private void returnToRoot(final InputManager inputManager) {
        int selectedIndex = this.rootSelection.getSelectedIndex();
        this.view = View.ROOT;
        this.rootSelection = new MenuSelection(ROOT_OPTION_COUNT, selectedIndex);
        captureTransitionKeys(inputManager);
    }

    private void returnToSettings(final InputManager inputManager) {
        int selectedIndex = this.settingsSelection.getSelectedIndex();
        this.view = View.SETTINGS;
        this.settingsSelection = new MenuSelection(SETTINGS_OPTION_COUNT, selectedIndex);
        captureTransitionKeys(inputManager);
    }

    private void captureTransitionKeys(final InputManager inputManager) {
        this.waitingForEscapeRelease = inputManager.isKeyDown(KeyEvent.VK_ESCAPE);
        this.waitingForConfirmRelease = isConfirmKeyDown(inputManager);
    }

    private static boolean isConfirmKeyDown(final InputManager inputManager) {
        return inputManager.isKeyDown(KeyEvent.VK_SPACE)
                || inputManager.isKeyDown(KeyEvent.VK_ENTER);
    }
}
