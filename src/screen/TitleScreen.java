package screen;

import audio.AudioManager;
import engine.Core;
import engine.Score;
import java.io.IOException;
import java.util.List;

/**
 * Implements the title screen.
 *
 * @author <a href="mailto:RobertoIA1987@gmail.com">Roberto Izquierdo Amo</a>
 *
 */
public class TitleScreen extends Screen {

    private static final Destination[] MENU_DESTINATIONS = {
        Destination.GAME_MODE, Destination.SHOP, Destination.HANGAR_MENU,
        Destination.HIGH_SCORES, Destination.PLAYER_RECORDS, Destination.SETTINGS,
        Destination.EXIT
    };

    private final MenuSelection menuSelection;
    private Score topScore;

    /**
     * Constructor, establishes the properties of the screen.
     *
     * @param width
     *               Screen width.
     * @param height
     *               Screen height.
     * @param fps
     *               Frames per second, frame rate at which the game is run.
     */
    public TitleScreen(final int width, final int height, final int fps) {
        super(width, height, fps);

        // Defaults to play.
        this.nextDestination = Destination.GAME_MODE;
        this.menuSelection = new MenuSelection(MENU_DESTINATIONS.length, 0);
        refreshTopScore();

        AudioManager.playBGM(MenuSelection.MENU_MUSIC);
    }

    /**
     * Updates the elements on screen and checks for events.
     */
    protected final void update() {
        super.update();
        int hoveredOption = drawManager.getMenuOptionAt(this,
                inputManager.getMouseX(), inputManager.getMouseY());
        MenuSelection.Result result = this.menuSelection.processInput(
                inputManager, inputDelay, hoveredOption, true);

        if (result == MenuSelection.Result.MOVED) {
            AudioManager.playSFX(MenuSelection.MENU_MOVE_SOUND);
        } else if (result == MenuSelection.Result.CONFIRMED) {
            this.nextDestination = MENU_DESTINATIONS[
                    this.menuSelection.getSelectedIndex()];
            AudioManager.playSFX(MenuSelection.MENU_SELECT_SOUND);
            this.isRunning = false;
        } else if (result == MenuSelection.Result.BACK) {
            this.nextDestination = Destination.EXIT;
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
            this.isRunning = false;
        }

        draw();
    }

    @Override
    public final void initialize() {
        super.initialize();
        refreshTopScore();
    }

    /**
     * Reloads the current #1 entry from the local high scores list.
     */
    final void refreshTopScore() {
        try {
            List<Score> highScores = Core.getFileManager().loadHighScores();
            this.topScore = (highScores != null && !highScores.isEmpty())
                ? highScores.get(0)
                : null;
        } catch (NumberFormatException | IOException e) {
            logger.warning("Couldn't load high scores!");
            this.topScore = null;
        }
    }

    /**
     * Returns the current #1 high score displayed in the main-menu banner.
     *
     * @return Top high score entry, or null when unavailable.
     */
    final Score getTopScore() {
        return this.topScore;
    }

    /**
     * Draws the elements associated with the screen.
     */
    private void draw() {
        drawManager.initDrawing(this);

        drawManager.drawTitle(this);
        drawManager.drawTopScoreBanner(this, this.topScore);
        drawManager.drawMenu(this, this.menuSelection.getSelectedIndex());

        drawManager.completeDrawing(this);
    }
}
