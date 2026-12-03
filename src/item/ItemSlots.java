package item;

import entity.item.Item;
import java.util.Objects;

/** Holds the two items available for use during a run. */
public final class ItemSlots implements ItemPickupReceiver {

    public static final int CAPACITY = 2;

    private record Slot(Item item, Runnable onUse) { }

    private final Slot[] slots = new Slot[CAPACITY];
    private int selectedIndex;

    public ItemSlots() { }

    /** Starts a run with a purchased item in the first slot. */
    public ItemSlots(final Item item, final Runnable onUse) {
        this.slots[0] = new Slot(Objects.requireNonNull(item), Objects.requireNonNull(onUse));
    }

    @Override
    public boolean onItemPickedUp(final Item item) {
        for (int i = 0; i < this.slots.length; i++) {
            if (this.slots[i] == null) {
                this.slots[i] = new Slot(item, null);
                return true;
            }
        }
        return false;
    }

    public void selectNext() {
        this.selectedIndex = (this.selectedIndex + 1) % this.slots.length;
    }

    public void useSelected(final ItemApplier applier) {
        Slot slot = this.slots[this.selectedIndex];
        if (slot != null && applier.use(slot.item())) {
            this.slots[this.selectedIndex] = null;
            if (slot.onUse() != null) slot.onUse().run();
        }
    }

    /** Returns the item in a zero-based slot, or null if it is empty. */
    public Item getItem(final int index) {
        Slot slot = this.slots[index];
        return slot == null ? null : slot.item();
    }

    public int getSelectedIndex() {
        return this.selectedIndex;
    }
}
