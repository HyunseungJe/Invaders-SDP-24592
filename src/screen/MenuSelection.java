package screen;

import java.awt.event.KeyEvent;

import engine.Core;
import engine.Cooldown;
import engine.InputManager;

/** Shared keyboard and mouse handling for vertical menus. */
final class MenuSelection {

    static final String MENU_MOVE_SOUND = "audio/sfx/menu_move.wav";
    static final String MENU_SELECT_SOUND = "audio/sfx/menu_select.wav";
    static final String MENU_BACK_SOUND = "audio/sfx/menu_back.wav";
    static final String MENU_MUSIC = "audio/bgm/music_menu.wav";

    private static final int SELECTION_TIME = 200;

    enum Result {
        NOTHING,
        MOVED,
        CONFIRMED,
        BACK
    }

    private final int optionCount;
    private final Cooldown selectionCooldown;
    private final boolean confirmOnPress;
    private int selectedIndex;
    private int lastHoveredOption = -1;
    private boolean wasMousePressed = true;
    private boolean wasConfirmDown;

    MenuSelection(final int optionCount, final int selectedIndex) {
        this(optionCount, selectedIndex, false);
    }

    /** With confirmOnPress, holding Space or Enter cannot confirm the same option again. */
    MenuSelection(final int optionCount, final int selectedIndex, final boolean confirmOnPress) {
        if (optionCount < 1 || selectedIndex < 0 || selectedIndex >= optionCount)
            throw new IllegalArgumentException("Invalid menu selection");

        this.optionCount = optionCount;
        this.selectedIndex = selectedIndex;
        this.confirmOnPress = confirmOnPress;
        this.selectionCooldown = Core.getCooldown(SELECTION_TIME);
        this.selectionCooldown.reset();
    }

    int getSelectedIndex() {
        return this.selectedIndex;
    }

    /**
     * Reads shared menu input and returns at most one action for this frame.
     * A click wins over hover and keyboard input; a hover transition wins over
     * keyboard input so a mouse selection cannot also move in the same frame.
     */
    Result processInput(final InputManager input, final Cooldown inputDelay,
            final int hoveredOption, final boolean acceptMenuInput) {
        boolean mousePressed = input.isMousePressed();
        boolean newMouseClick = mousePressed && !this.wasMousePressed;
        this.wasMousePressed = mousePressed;
        boolean confirmDown = input.isKeyDown(KeyEvent.VK_SPACE) || input.isKeyDown(KeyEvent.VK_ENTER);
        boolean newConfirm = confirmDown && !this.wasConfirmDown;
        this.wasConfirmDown = confirmDown;

        int previousHoveredOption = this.lastHoveredOption;
        this.lastHoveredOption = hoveredOption;

        boolean inputDelayFinished = inputDelay.checkFinished();
        if (acceptMenuInput && newMouseClick && isValidOption(hoveredOption)
                && inputDelayFinished) {
            this.selectedIndex = hoveredOption;
            this.selectionCooldown.reset();
            return Result.CONFIRMED;
        }

        if (acceptMenuInput && isValidOption(hoveredOption)
                && hoveredOption != previousHoveredOption
                && hoveredOption != this.selectedIndex) {
            this.selectedIndex = hoveredOption;
            return Result.MOVED;
        }

        if (!acceptMenuInput || !inputDelayFinished)
            return Result.NOTHING;

        if (confirmOnPress && newConfirm) {
            this.selectionCooldown.reset();
            return Result.CONFIRMED;
        }
        if (!this.selectionCooldown.checkFinished())
            return Result.NOTHING;

        if (input.isKeyDown(KeyEvent.VK_UP) || input.isKeyDown(KeyEvent.VK_W)) {
            moveUp();
            this.selectionCooldown.reset();
            return Result.MOVED;
        }
        if (input.isKeyDown(KeyEvent.VK_DOWN) || input.isKeyDown(KeyEvent.VK_S)) {
            moveDown();
            this.selectionCooldown.reset();
            return Result.MOVED;
        }
        if (!confirmOnPress && confirmDown) {
            this.selectionCooldown.reset();
            return Result.CONFIRMED;
        }
        if (input.isKeyDown(KeyEvent.VK_ESCAPE)) {
            this.selectionCooldown.reset();
            return Result.BACK;
        }
        return Result.NOTHING;
    }

    boolean canAcceptExtraInput(final Cooldown inputDelay) {
        return inputDelay.checkFinished() && this.selectionCooldown.checkFinished();
    }

    void resetCooldown() {
        this.selectionCooldown.reset();
    }

    void moveUp() {
        this.selectedIndex = (this.selectedIndex - 1 + this.optionCount)
                % this.optionCount;
    }

    void moveDown() {
        this.selectedIndex = (this.selectedIndex + 1) % this.optionCount;
    }

    private boolean isValidOption(final int option) {
        return option >= 0 && option < this.optionCount;
    }
}
