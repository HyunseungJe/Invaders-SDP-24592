package screen;

import java.awt.event.KeyEvent;

import audio.AudioControls;
import audio.AudioManager;

/**
 * Implements the audio settings screen.
 * Lets the player change the BGM volume, the SFX volume, and the mute state.
 */
public class AudioControlScreen extends Screen {

    /** Menu option for the background music volume. */
    private static final int BGM_VOLUME_OPTION = 0;

    /** Menu option for the sound effect volume. */
    private static final int SFX_VOLUME_OPTION = 1;

    /** Menu option for the global mute state. */
    private static final int MUTE_OPTION = 2;

    /** Number of menu options. */
    private static final int OPTION_COUNT = 3;

    /** Amount the volume changes with one key press. */
    private static final int VOLUME_STEP = 5;

    /** Lowest volume. */
    private static final int MIN_VOLUME = 0;

    /** Highest volume. */
    private static final int MAX_VOLUME = 100;

    private final MenuSelection menuSelection;

    /**
     * Constructor, establishes the properties of the screen.
     *
     * @param width
     *            Screen width.
     * @param height
     *            Screen height.
     * @param fps
     *            Frames per second, frame rate at which the game is run.
     */
    public AudioControlScreen(final int width, final int height, final int fps) {
        super(width, height, fps);

        // Returns to the main menu when closed.
        this.nextDestination = Destination.SETTINGS;
        // Defaults to the BGM volume.
        this.menuSelection = new MenuSelection(OPTION_COUNT, BGM_VOLUME_OPTION);
    }

    /**
     * Updates the elements on screen and checks for events.
     */
    protected final void update() {
        super.update();

        int hoveredOption = drawManager.getAudioSettingsOptionAt(this,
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
            this.isRunning = false;
        } else if (this.menuSelection.canAcceptExtraInput(this.inputDelay)) {
            handleExtraInput();
        }

        draw();
    }

    /**
     * Turns off the global mute key, because update already toggles
     * the mute state with the M key on this screen.
     *
     * @return Always false.
     */
    @Override
    protected boolean usesGlobalMuteKey() {
        return false;
    }

    private void handleExtraInput() {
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

    /**
     * Changes the background music volume.
     * The result is kept between the lowest and the highest volume, and is
     * saved so it is kept after the game exits.
     *
     * @param amount
     *            Amount to add to the volume. Negative to lower it.
     */
    private void changeBGMVolume(final int amount) {
        int volume = AudioManager.getBGMVolume() + amount;
        volume = Math.max(MIN_VOLUME, Math.min(MAX_VOLUME, volume));
        AudioManager.setBGMVolume(volume);
        AudioControls.saveBGMVolume();
    }

    /**
     * Changes the sound effect volume.
     * The result is kept between the lowest and the highest volume, and is
     * saved so it is kept after the game exits.
     *
     * @param amount
     *            Amount to add to the volume. Negative to lower it.
     */
    private void changeSFXVolume(final int amount) {
        int volume = AudioManager.getSFXVolume() + amount;
        volume = Math.max(MIN_VOLUME, Math.min(MAX_VOLUME, volume));
        AudioManager.setSFXVolume(volume);
        AudioControls.saveSFXVolume();
    }

    /**
     * Draws the elements associated with the screen.
     * The current settings are read from the AudioManager.
     */
    private void draw() {
        drawManager.initDrawing(this);

        drawManager.drawAudioSettings(this, this.menuSelection.getSelectedIndex(),
                AudioManager.getBGMVolume(), AudioManager.getSFXVolume(),
                AudioManager.isMuted());

        drawManager.completeDrawing(this);
    }
}
