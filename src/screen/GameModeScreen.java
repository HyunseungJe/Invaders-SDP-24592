package screen;

import audio.AudioManager;

public class GameModeScreen extends Screen {

    private static final int NUM_CHOICES = 2;

    private final MenuSelection menuSelection;

    public GameModeScreen(final int width, final int height, final int fps) {
        super(width, height, fps);
        this.menuSelection = new MenuSelection(NUM_CHOICES, 0);
        this.nextDestination = Destination.CAMPAIGN;
    }

    protected final void update() {
        super.update();

        int hoveredOption = drawManager.getGameModeMenuOptionAt(this,
                inputManager.getMouseX(), inputManager.getMouseY());
        MenuSelection.Result result = this.menuSelection.processInput(
                inputManager, inputDelay, hoveredOption, true);

        if (result == MenuSelection.Result.MOVED) {
            AudioManager.playSFX(MenuSelection.MENU_MOVE_SOUND);
        } else if (result == MenuSelection.Result.CONFIRMED) {
            this.nextDestination = this.menuSelection.getSelectedIndex() == 0
                    ? Destination.CAMPAIGN : Destination.TITLE;
            this.isRunning = false;
            AudioManager.playSFX(this.nextDestination == Destination.TITLE
                    ? MenuSelection.MENU_BACK_SOUND : MenuSelection.MENU_SELECT_SOUND);
        } else if (result == MenuSelection.Result.BACK) {
            this.nextDestination = Destination.TITLE;
            this.isRunning = false;
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
        }

        draw();
    }

    public final int getSelectedGameMode() {
        return this.menuSelection.getSelectedIndex();
    }

    private void draw() {
        drawManager.initDrawing(this);
        drawManager.drawGameModeMenu(this, this.menuSelection.getSelectedIndex());
        drawManager.completeDrawing(this);
    }
}
