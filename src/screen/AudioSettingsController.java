package screen;

import java.awt.event.KeyEvent;

import audio.AudioControls;
import audio.AudioManager;
import engine.Cooldown;
import engine.DrawManager;
import engine.InputManager;

/**
 * Shared state, input handling, and rendering for audio settings.
 * Used by both {@link AudioControlScreen} and the in-game {@link PauseMenu}.
 */
final class AudioSettingsController {

    /** Menu option for the background music volume. */
    static final int BGM_VOLUME_OPTION = 0;

    /** Menu option for the sound effect volume. */
    static final int SFX_VOLUME_OPTION = 1;

    /** Menu option for the global mute state. */
    static final int MUTE_OPTION = 2;

    /** Number of menu options. */
    static final int OPTION_COUNT = 3;

    /** Amount the volume changes with one key press. */
    private static final int VOLUME_STEP = 5;

    /** Lowest volume. */
    private static final int MIN_VOLUME = 0;

    /** Highest volume. */
    private static final int MAX_VOLUME = 100;

    private final MenuSelection menuSelection;

    AudioSettingsController() {
        this(new MenuSelection(OPTION_COUNT, BGM_VOLUME_OPTION));
    }

    AudioSettingsController(final MenuSelection menuSelection) {
        this.menuSelection = menuSelection;
    }

    /**
     * Processes one frame of audio settings input.
     *
     * @return True if the user requested to leave the audio settings view.
     */
    boolean update(final Screen screen, final DrawManager drawManager,
            final InputManager inputManager, final Cooldown inputDelay) {
        int hoveredOption = drawManager.getAudioSettingsOptionAt(screen,
                OPTION_COUNT, inputManager.getMouseX(), inputManager.getMouseY());
        MenuSelection.Result result = this.menuSelection.processInput(
                inputManager, inputDelay, hoveredOption, true);

        if (result == MenuSelection.Result.MOVED) {
            AudioManager.playSFX(MenuSelection.MENU_MOVE_SOUND);
        } else if (result == MenuSelection.Result.CONFIRMED) {
            if (this.menuSelection.getSelectedIndex() == MUTE_OPTION)
                AudioControls.toggleMute();
        } else if (result == MenuSelection.Result.BACK) {
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
            return true;
        } else if (this.menuSelection.canAcceptExtraInput(inputDelay)) {
            handleExtraInput(inputManager);
        }

        return false;
    }

    void draw(final Screen screen, final DrawManager drawManager) {
        drawManager.drawAudioSettings(screen, this.menuSelection.getSelectedIndex(),
                AudioManager.getBGMVolume(), AudioManager.getSFXVolume(),
                AudioManager.isMuted());
    }

    MenuSelection getMenuSelection() {
        return this.menuSelection;
    }

    private void handleExtraInput(final InputManager inputManager) {
        int selectedOption = this.menuSelection.getSelectedIndex();
        boolean changed = false;

        // Left and right change the volume of the selected option only.
        if (selectedOption == BGM_VOLUME_OPTION) {
            if (inputManager.isKeyDown(KeyEvent.VK_LEFT)
                    || inputManager.isKeyDown(KeyEvent.VK_A)) {
                changeBGMVolume(-VOLUME_STEP);
                changed = true;
            } else if (inputManager.isKeyDown(KeyEvent.VK_RIGHT)
                    || inputManager.isKeyDown(KeyEvent.VK_D)) {
                changeBGMVolume(VOLUME_STEP);
                changed = true;
            }
        } else if (selectedOption == SFX_VOLUME_OPTION) {
            if (inputManager.isKeyDown(KeyEvent.VK_LEFT)
                    || inputManager.isKeyDown(KeyEvent.VK_A)) {
                changeSFXVolume(-VOLUME_STEP);
                changed = true;
            } else if (inputManager.isKeyDown(KeyEvent.VK_RIGHT)
                    || inputManager.isKeyDown(KeyEvent.VK_D)) {
                changeSFXVolume(VOLUME_STEP);
                changed = true;
            }
        }

        // M toggles the mute state, whichever option is selected.
        if (inputManager.isKeyDown(KeyEvent.VK_M)) {
            AudioControls.toggleMute();
            changed = true;
        }

        if (changed) {
            this.menuSelection.resetCooldown();
            AudioManager.playSFX(MenuSelection.MENU_MOVE_SOUND);
        }
    }

    private void changeBGMVolume(final int amount) {
        int volume = AudioManager.getBGMVolume() + amount;
        volume = Math.max(MIN_VOLUME, Math.min(MAX_VOLUME, volume));
        AudioManager.setBGMVolume(volume);
        AudioControls.saveBGMVolume();
    }

    private void changeSFXVolume(final int amount) {
        int volume = AudioManager.getSFXVolume() + amount;
        volume = Math.max(MIN_VOLUME, Math.min(MAX_VOLUME, volume));
        AudioManager.setSFXVolume(volume);
        AudioControls.saveSFXVolume();
    }
}
