package screen;

import audio.AudioManager;

/** Menu for choosing a Hangar action. */
public class HangarMenuScreen extends Screen {

    private final MenuSelection menuSelection;

    public HangarMenuScreen(final int width, final int height, final int fps) {
        super(width, height, fps);

        this.nextDestination = Destination.TITLE;
        this.menuSelection = new MenuSelection(3, 0);
    }

    @Override
    protected void update() {
        super.update();
        int hoveredOption = drawManager.getHangarMenuOptionAt(this,
                inputManager.getMouseX(), inputManager.getMouseY());
        MenuSelection.Result result = this.menuSelection.processInput(
                inputManager, inputDelay, hoveredOption, true);

        if (result == MenuSelection.Result.MOVED) {
            AudioManager.playSFX(MenuSelection.MENU_MOVE_SOUND);
        } else if (result == MenuSelection.Result.CONFIRMED) {
            selectOption();
        } else if (result == MenuSelection.Result.BACK) {
            this.nextDestination = Destination.TITLE;
            this.isRunning = false;
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
        }

        draw();
    }

    private void selectOption() {
        if (this.menuSelection.getSelectedIndex() == 0) {
            this.nextDestination = Destination.SHIP_SELECTION;
        } else if (this.menuSelection.getSelectedIndex() == 1) {
            this.nextDestination = Destination.SHIP_CUSTOMIZATION;
        } else {
            this.nextDestination = Destination.TITLE;
        }

        this.isRunning = false;
        if (this.nextDestination == Destination.TITLE) {
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
        } else {
            AudioManager.playSFX(MenuSelection.MENU_SELECT_SOUND);
        }
    }

    private void draw() {
        this.drawManager.initDrawing(this);
        this.drawManager.drawHangarMenu(this, this.menuSelection.getSelectedIndex());
        this.drawManager.completeDrawing(this);
    }
}
