package screen;

import audio.AudioManager;
import engine.GameplayConfig;

public class GameplaySettingsScreen extends Screen {
    private static final int OPTION_COUNT = 3;

    private final MenuSelection menuSelection;
    private int savedDifficulty;

    public GameplaySettingsScreen(final int width, final int height,
            final int fps) {
        super(width, height, fps);
        this.nextDestination = Destination.SETTINGS;
        this.savedDifficulty = GameplayConfig.getDifficulty();
        this.menuSelection = new MenuSelection(OPTION_COUNT, this.savedDifficulty);
    }

    @Override
    protected void update() {
        super.update();
        int hoveredOption = drawManager.getGameplaySettingsOptionAt(this,
                inputManager.getMouseX(), inputManager.getMouseY());
        MenuSelection.Result result = this.menuSelection.processInput(
                inputManager, inputDelay, hoveredOption, true);

        if (result == MenuSelection.Result.MOVED) {
            AudioManager.playSFX(MenuSelection.MENU_MOVE_SOUND);
        } else if (result == MenuSelection.Result.CONFIRMED) {
            confirmDifficulty();
        } else if (result == MenuSelection.Result.BACK) {
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
            nextDestination = Destination.SETTINGS;
            isRunning = false;
        }

        draw();
    }

    /**
     * Saves the selected difficulty and returns to the settings menu.
     */
    private void confirmDifficulty() {
        this.savedDifficulty = this.menuSelection.getSelectedIndex();
        GameplayConfig.setDifficulty(this.savedDifficulty);
        AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
        nextDestination = Destination.SETTINGS;
        isRunning = false;
    }

    private void draw() {
        drawManager.initDrawing(this);
        drawManager.drawGameplaySettings(this, this.menuSelection.getSelectedIndex(),
                this.savedDifficulty);
        drawManager.completeDrawing(this);
    }
}
