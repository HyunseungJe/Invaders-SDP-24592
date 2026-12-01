package item;

import entity.item.Item;
import entity.item.ItemEffectContext;

/** Applies items on use, routing timed effects through BuffManager. */
public class ItemApplier {

    private final BuffManager buffManager;
    private final ItemEffectContext context;

    public ItemApplier(final BuffManager buffManager,
                       final ItemEffectContext context) {
        this.buffManager = buffManager;
        this.context = context;
    }

    /** Returns whether the item took effect and can be consumed. */
    public boolean use(final Item item) {
        if (item.isTimed()) {
            return this.buffManager.activate(item, this.context);
        }
        return item.applyEffect(this.context);
    }
}
