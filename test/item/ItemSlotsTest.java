package item;

import entity.item.Item;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemSlotsTest {
    private final Item purchased = ConsumableType.HYPERFIRE.createItem();
    private final AtomicInteger purchaseUses = new AtomicInteger();
    private final ItemSlots slots = new ItemSlots(purchased, purchaseUses::incrementAndGet);

    @Test
    void successfulUseClearsThePurchasedSlotAndRecordsUseOnce() {
        assertEquals(0, slots.getSelectedIndex());
        assertSame(purchased, slots.getItem(0));

        slots.useSelected(applierFor(purchased, true));
        assertNull(slots.getItem(0));
        assertEquals(1, purchaseUses.get());

        slots.useSelected(applierFor(purchased, true));
        assertEquals(1, purchaseUses.get());
    }

    @Test
    void blockedUseKeepsThePurchasedItemForAnotherAttempt() {
        slots.useSelected(applierFor(purchased, false));
        assertSame(purchased, slots.getItem(0));
        assertEquals(0, purchaseUses.get());

        slots.useSelected(applierFor(purchased, true));
        assertNull(slots.getItem(0));
        assertEquals(1, purchaseUses.get());
    }

    @Test
    void usingASecondSlotPickupDoesNotConsumeTheUnusedPurchase() {
        Item pickup = ConsumableType.CLUSTER_GRENADE.createItem();
        assertNull(slots.getItem(1));
        assertTrue(slots.onItemPickedUp(pickup));
        assertSame(purchased, slots.getItem(0));
        assertSame(pickup, slots.getItem(1));
        assertEquals(0, purchaseUses.get());

        slots.selectNext();
        slots.useSelected(applierFor(pickup, true));

        assertSame(purchased, slots.getItem(0));
        assertNull(slots.getItem(1));
        assertEquals(0, purchaseUses.get());
    }

    private ItemApplier applierFor(Item expected, boolean applied) {
        return new ItemApplier(null, null) {
            @Override
            public boolean use(Item item) {
                assertSame(expected, item);
                return applied;
            }
        };
    }
}
