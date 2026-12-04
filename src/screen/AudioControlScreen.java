package screen;

/**
 * Implements the audio settings screen.
 * Lets the player change the BGM volume, the SFX volume, and the mute state.
 */
public class AudioControlScreen extends Screen {

    private final MenuSelection menuSelection;
    private final AudioSettingsController controller;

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

        // Returns to the settings menu when closed.
        this.nextDestination = Destination.SETTINGS;
        // Defaults to the BGM volume.
        this.menuSelection = new MenuSelection(
                AudioSettingsController.OPTION_COUNT,
                AudioSettingsController.BGM_VOLUME_OPTION);
        this.controller = new AudioSettingsController(this.menuSelection);
    }

    /**
     * Updates the elements on screen and checks for events.
     */
    protected final void update() {
        super.update();

        if (this.controller.update(this, this.drawManager, this.inputManager,
                this.inputDelay)) {
            this.isRunning = false;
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

    /**
     * Draws the elements associated with the screen.
     * The current settings are read from the AudioManager.
     */
    private void draw() {
        drawManager.initDrawing(this);
        this.controller.draw(this, this.drawManager);
        drawManager.completeDrawing(this);
    }
}
