package screen;

import engine.ControlsConfig;

public class ControlsSettingsScreen extends Screen {

    private final MenuSelection menuSelection;
    private final ControlsSettingsController controller;

    public ControlsSettingsScreen(final int width, final int height,
            final int fps) {
        super(width, height, fps);
        this.nextDestination = Destination.SETTINGS;
        this.menuSelection = new MenuSelection(
                ControlsSettingsController.OPTION_COUNT, ControlsConfig.LEFT);
        this.controller = new ControlsSettingsController(this.menuSelection);
    }

    @Override
    protected void update() {
        super.update();
        if (this.controller.update(this, this.drawManager, this.inputManager,
                this.inputDelay)) {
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
        return !this.controller.isWaitingForKey();
    }

    private void draw() {
        drawManager.initDrawing(this);
        this.controller.draw(this, this.drawManager);
        drawManager.completeDrawing(this);
    }
}
