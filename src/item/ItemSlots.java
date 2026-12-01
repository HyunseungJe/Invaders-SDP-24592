package item;

import entity.item.Item;

/** Holds the two pickups available for use during a run. */
public final class ItemSlots implements ItemPickupReceiver {

    public static final int CAPACITY = 2;

    private final Item[] items = new Item[CAPACITY];
    private int selectedIndex;

    @Override
    public boolean onItemPickedUp(final Item item) {
        for (int i = 0; i < this.items.length; i++) {
            if (this.items[i] == null) {
                this.items[i] = item;
                return true;
            }
        }
        return false;
    }

    public void selectNext() {
        this.selectedIndex = (this.selectedIndex + 1) % this.items.length;
    }

    public void useSelected(final ItemApplier applier) {
        Item item = this.items[this.selectedIndex];
        if (item != null && applier.use(item)) {
            this.items[this.selectedIndex] = null;
        }
    }

    /** Returns the item in a zero-based slot, or null if it is empty. */
    public Item getItem(final int index) {
        return this.items[index];
    }

    public int getSelectedIndex() {
        return this.selectedIndex;
    }
}
