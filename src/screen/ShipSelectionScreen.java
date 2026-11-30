package screen;

import engine.Core;
import entity.ShipType;
import audio.AudioManager;

/**
 * Screen where the player selects a ship type in the Hangar.
 */
public class ShipSelectionScreen extends Screen {

    private final ShipType[] shipTypes = ShipType.values();
    private final MenuSelection menuSelection;
    /** Whether the highlighted ship was confirmed rather than cancelled. */
    private boolean selectionConfirmed;

    /**
     * Constructor, establishes the properties of the screen.
     *
     * @param width  Screen width.
     * @param height Screen height.
     * @param fps    Frames per second.
     */
    public ShipSelectionScreen(final int width, final int height, final int fps) {
        super(width, height, fps);

        this.nextDestination = Destination.HANGAR_MENU;
        this.menuSelection = new MenuSelection(this.shipTypes.length, 0);
    }

    @Override
    public void initialize() {
        this.selectionConfirmed = false;
        this.nextDestination = Destination.HANGAR_MENU;
    }

    @Override
    protected void update() {
        super.update();

        int hoveredIndex = drawManager.getShipSelectionOptionAt(
                this, this.shipTypes, inputManager.getMouseX(), inputManager.getMouseY());
        MenuSelection.Result result = this.menuSelection.processInput(
                inputManager, inputDelay, hoveredIndex, true);

        if (result == MenuSelection.Result.MOVED) {
            AudioManager.playSFX(MenuSelection.MENU_MOVE_SOUND);
        } else if (result == MenuSelection.Result.CONFIRMED) {
            confirmSelection();
        } else if (result == MenuSelection.Result.BACK) {
            this.selectionConfirmed = false;
            this.nextDestination = Destination.HANGAR_MENU;
            this.isRunning = false;
            AudioManager.playSFX(MenuSelection.MENU_BACK_SOUND);
        }

        draw();
    }

    private void confirmSelection() {
        if (!Core.getShopController().isShipAvailable(getSelectedShip())) return;
        this.selectionConfirmed = true;
        this.nextDestination = Destination.HANGAR_MENU;
        this.isRunning = false;
        AudioManager.playSFX(MenuSelection.MENU_SELECT_SOUND);
    }

    private void draw() {
        this.drawManager.initDrawing(this);
        this.drawManager.drawShipSelection(
                this, this.shipTypes, this.menuSelection.getSelectedIndex());
        this.drawManager.completeDrawing(this);
    }

    /** Returns whether the player confirmed an available ship during this visit. */
    public final boolean wasSelectionConfirmed() {
        return this.selectionConfirmed;
    }

    public final ShipType getSelectedShip() {
        return this.shipTypes[this.menuSelection.getSelectedIndex()];
    }
}
