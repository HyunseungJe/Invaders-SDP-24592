package currency;

import java.util.HashMap;
import java.util.Map;

/** Shared balance, permanent ownership and consumable inventory. */
public class PlayerAssets {
    public enum UnlockResult { UNLOCKED, INSUFFICIENT_CURRENCY, UNLOCK_REJECTED }
    public enum ItemPurchaseResult { PURCHASED, INSUFFICIENT_CURRENCY, QUANTITY_LIMIT_REACHED }

    private CurrencyBalance currencyBalance = new CurrencyBalance();
    private UnlockManager unlockManager = new UnlockManager();
    private Map<String, Integer> itemQuantities = new HashMap<>();

    public int getBalance() {
        return currencyBalance.getBalance();
    }

    public boolean canAfford(int amount) {
        return currencyBalance.canAfford(amount);
    }

    public boolean isUnlocked(String contentId) {
        return unlockManager.isUnlocked(contentId);
    }

    boolean addCurrency(int amount) {
        return currencyBalance.add(amount);
    }

    boolean deductCurrency(int amount) {
        return currencyBalance.deduct(amount);
    }

    boolean unlock(String contentId) {
        return unlockManager.unlock(contentId);
    }

    /** Deducts currency for an unlock and refunds it if ownership cannot be granted. */
    public UnlockResult unlockWithCurrency(String contentId, int amount) {
        if (!deductCurrency(amount)) {
            return UnlockResult.INSUFFICIENT_CURRENCY;
        }
        if (!unlock(contentId)) {
            addCurrency(amount);
            return UnlockResult.UNLOCK_REJECTED;
        }
        return UnlockResult.UNLOCKED;
    }

    public ItemPurchaseResult buyItem(String itemId, int amount) {
        if (itemId == null || itemId.isBlank() || amount <= 0) {
            throw new IllegalArgumentException("An item purchase needs an ID and a positive price.");
        }
        int quantity = itemQuantities.getOrDefault(itemId, 0);
        if (quantity == Integer.MAX_VALUE) {
            return ItemPurchaseResult.QUANTITY_LIMIT_REACHED;
        }
        if (!deductCurrency(amount)) {
            return ItemPurchaseResult.INSUFFICIENT_CURRENCY;
        }
        itemQuantities.put(itemId, quantity + 1);
        return ItemPurchaseResult.PURCHASED;
    }

    public boolean consumeItem(String itemId) {
        int quantity = itemQuantities.getOrDefault(itemId, 0);
        if (quantity == 0) return false;
        if (quantity == 1) {
            itemQuantities.remove(itemId);
        } else {
            itemQuantities.put(itemId, quantity - 1);
        }
        return true;
    }

    public PlayerAssetsState snapshot() {
        return new PlayerAssetsState(getBalance(), unlockManager.copyUnlockedContentIds(),
                itemQuantities);
    }

    /** Restore the validated snapshot atomically, retaining all saved item IDs. */
    public boolean restore(PlayerAssetsState state) {
        if (state == null) return false;
        CurrencyBalance restoredBalance;
        try {
            restoredBalance = new CurrencyBalance(state.getBalance());
        } catch (IllegalArgumentException exception) {
            return false;
        }
        UnlockManager restoredUnlocks = new UnlockManager();
        for (String id : state.getUnlockedContentIds()) {
            if (!restoredUnlocks.unlock(id)) return false;
        }
        currencyBalance = restoredBalance;
        unlockManager = restoredUnlocks;
        itemQuantities = new HashMap<>(state.getItemQuantities());
        return true;
    }
}
