package screen;

import audio.AudioManager;

public class SettingsScreen extends Screen {

    private static final int AUDIO_OPTION = 0;
    private static final int CONTROLS_OPTION = 1;
    private static final int GAMEPLAY_OPTION = 2;
    private static final int BACK_OPTION = 3;
    private static final int OPTION_COUNT = 4;

    private final MenuSelection menuSelection;

    public SettingsScreen(final int width, final int height, final int fps) {
        super(width, height, fps);
        this.nextDestination = Destination.TITLE; // Retour au menu principal
        this.menuSelection = new MenuSelection(OPTION_COUNT, AUDIO_OPTION);
    }

    @Override
    protected void update() {
        super.update();
        int hoveredOption = drawManager.getSettingsMenuOptionAt(this,
                inputManager.getMouseX(), inputManager.getMouseY());
        MenuSelection.Result result = this.menuSelection.processInput(
                inputManager, inputDelay, hoveredOption, true);

        if (result == MenuSelection.Result.MOVED) {
            AudioManager.playSFX(MenuSelection.MENU_MOVE_SOUND);
        } else if (result == MenuSelection.Result.CONFIRMED) {
            confirmSelectedOption();
        } else if (result == MenuSelection.Result.BACK) {
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
            this.nextDestination = Destination.TITLE;
            this.isRunning = false;
        }

        draw();
    }

    /**
     * Opens the screen of the selected option.
     */
    private void confirmSelectedOption() {
        switch (this.menuSelection.getSelectedIndex()) {
        case AUDIO_OPTION:
            this.nextDestination = Destination.AUDIO_SETTINGS;
            break;
        case CONTROLS_OPTION:
            this.nextDestination = Destination.CONTROLS_SETTINGS;
            break;
        case GAMEPLAY_OPTION:
            this.nextDestination = Destination.GAMEPLAY_SETTINGS;
            break;
        case BACK_OPTION:
        default:
            this.nextDestination = Destination.TITLE;
            break;
        }
        if(this.menuSelection.getSelectedIndex() == BACK_OPTION){
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
        }
        else {
            AudioManager.playSFX(MenuSelection.MENU_SELECT_SOUND);
        }
        this.isRunning = false;
    }

    private void draw() {
        drawManager.initDrawing(this);
        drawManager.drawSettingsMenu(this, this.menuSelection.getSelectedIndex());
        drawManager.completeDrawing(this);
    }
}
