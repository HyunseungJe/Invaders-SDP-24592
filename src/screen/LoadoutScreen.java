package screen;

import audio.AudioManager;
import entity.item.Item;
import item.ConsumableType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import shop.ShopProduct;
import shop.ShopProducts;

/** Lets the player choose one owned consumable before starting a Campaign run. */
public final class LoadoutScreen extends Screen {
    public static final int VISIBLE_ROWS = 4;

    public record OwnedItem(ShopProduct product, ConsumableType type, int quantity, Item icon) { }

    public record View(List<OwnedItem> items, int focusedIndex, int equippedIndex, int firstVisible) {
        public int visibleEnd() {
            return Math.min(items.size(), firstVisible + VISIBLE_ROWS);
        }
    }

    private final List<OwnedItem> items;
    private final MenuSelection menuSelection;
    private int equippedIndex = -1;
    private int firstVisible;

    public LoadoutScreen(final int width, final int height, final int fps,
            final List<ShopProduct> products, final Map<String, Integer> inventory) {
        super(width, height, fps);
        List<OwnedItem> owned = new ArrayList<>();
        for (ShopProduct product : products) {
            int quantity = inventory.getOrDefault(product.getId(), 0);
            if (quantity <= 0) continue;
            ConsumableType type = ShopProducts.consumableTypeOf(product);
            if (type != null) owned.add(new OwnedItem(product, type, quantity, type.createItem()));
        }
        this.items = List.copyOf(owned);
        this.menuSelection = new MenuSelection(items.size() + 2, 0, true);
        this.nextDestination = Destination.GAME_MODE;
    }

    @Override
    protected void update() {
        super.update();
        int hoveredOption = drawManager.getLoadoutMenuOptionAt(this, view(),
                inputManager.getMouseX(), inputManager.getMouseY());
        switch (menuSelection.processInput(inputManager, inputDelay, hoveredOption, true)) {
            case MOVED -> moveFocusIntoView();
            case CONFIRMED -> confirmOption();
            case BACK -> close(Destination.GAME_MODE);
            case NOTHING -> { }
        }
        drawManager.initDrawing(this);
        drawManager.drawLoadout(this, view());
        drawManager.completeDrawing(this);
    }

    private void confirmOption() {
        int focused = menuSelection.getSelectedIndex();
        if (focused < items.size()) {
            equippedIndex = equippedIndex == focused ? -1 : focused;
            AudioManager.playSFX(MenuSelection.MENU_SELECT_SOUND);
        } else {
            close(focused == items.size() ? Destination.CAMPAIGN : Destination.GAME_MODE);
        }
    }

    private void moveFocusIntoView() {
        int focused = menuSelection.getSelectedIndex();
        if (focused < items.size()) {
            firstVisible = Math.min(focused, Math.max(firstVisible, focused - VISIBLE_ROWS + 1));
        }
        AudioManager.playSFX(MenuSelection.MENU_MOVE_SOUND);
    }

    private void close(Destination destination) {
        nextDestination = destination;
        isRunning = false;
        AudioManager.playSFX(destination == Destination.CAMPAIGN
                ? MenuSelection.MENU_SELECT_SOUND : MenuSelection.MENU_BACK_SOUND);
    }

    private View view() {
        return new View(items, menuSelection.getSelectedIndex(), equippedIndex, firstVisible);
    }

    public ConsumableType getSelectedItem() {
        return equippedIndex < 0 ? null : items.get(equippedIndex).type();
    }
}
