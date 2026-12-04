package currency;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Represents an immutable snapshot of the player's persistent asset state.
 */
public final class PlayerAssetsState {

    private final int balance;
    private final Set<String> unlockedContentIds;
    private final Map<String, Integer> itemQuantities;
    private final Map<String, String> equippedSkins;

    /**
     * Creates an immutable asset snapshot with validated defensive copies.
     *
     * @param balance the non-negative currency balance
     * @param unlockedContentIds unlocked IDs; null set is treated as empty
     * @param itemQuantities item quantities; null map is treated as empty
     * @throws IllegalArgumentException if balance is negative, an ID is null
     * or blank, or a quantity is null or non-positive
     */
    public PlayerAssetsState(int balance, Set<String> unlockedContentIds, Map<String, Integer> itemQuantities) {
        this(balance, unlockedContentIds, itemQuantities, Collections.emptyMap());
    }

    /**
     * Creates an immutable asset snapshot including per-ship equipped skin IDs.
     *
     * @param balance the non-negative currency balance
     * @param unlockedContentIds unlocked IDs; null set is treated as empty
     * @param itemQuantities item quantities; null map is treated as empty
     * @param equippedSkins map of ship IDs to equipped skin IDs; null map is treated as empty
     * @throws IllegalArgumentException if any invariant is violated
     */
    public PlayerAssetsState(int balance, Set<String> unlockedContentIds, Map<String, Integer> itemQuantities,
            Map<String, String> equippedSkins) {
        if (balance < 0) {
            throw new IllegalArgumentException("Balance cannot be negative.");
        }
        this.balance = balance;

        // Validate and defensively copy unlocked content IDs
        Set<String> copyUnlocks = new HashSet<>();
        if (unlockedContentIds != null) {
            for (String id : unlockedContentIds) {
                if (id == null || id.trim().isEmpty()) {
                    throw new IllegalArgumentException("Unlocked content ID cannot be null or blank.");
                }
                copyUnlocks.add(id);
            }
        }
        this.unlockedContentIds = Collections.unmodifiableSet(copyUnlocks);

        // Validate and defensively copy item quantities
        Map<String, Integer> copyItems = new HashMap<>();
        if (itemQuantities != null) {
            for (Map.Entry<String, Integer> entry : itemQuantities.entrySet()) {
                String itemId = entry.getKey();
                Integer quantity = entry.getValue();

                if (itemId == null || itemId.trim().isEmpty()) {
                    throw new IllegalArgumentException("Item ID cannot be null or blank.");
                }
                if (quantity == null || quantity <= 0) {
                    throw new IllegalArgumentException("Item quantity must be greater than 0.");
                }
                copyItems.put(itemId, quantity);
            }
        }
        this.itemQuantities = Collections.unmodifiableMap(copyItems);

        // Validate and defensively copy per-ship equipped skin selections
        Map<String, String> copySkins = new HashMap<>();
        if (equippedSkins != null) {
            for (Map.Entry<String, String> entry : equippedSkins.entrySet()) {
                String shipId = entry.getKey();
                String skinId = entry.getValue();

                if (shipId == null || shipId.trim().isEmpty()) {
                    throw new IllegalArgumentException("Ship ID cannot be null or blank.");
                }
                if (skinId == null || skinId.trim().isEmpty()) {
                    throw new IllegalArgumentException("Equipped skin ID cannot be null or blank.");
                }
                copySkins.put(shipId, skinId);
            }
        }
        this.equippedSkins = Collections.unmodifiableMap(copySkins);
    }

    /**
     * Returns the currency balance in this snapshot.
     *
     * @return the current balance
     */
    public int getBalance() {
        return balance;
    }

    /**
     * Returns the unlocked content IDs in this snapshot.
     *
     * @return an unmodifiable set of unlocked IDs; never null
     */
    public Set<String> getUnlockedContentIds() {
        return unlockedContentIds;
    }

    /**
     * Returns saved item quantities, including IDs from older catalogs.
     *
     * @return an unmodifiable map of item IDs to quantities; never null
     */
    public Map<String, Integer> getItemQuantities() {
        return itemQuantities;
    }

    /**
     * Returns saved per-ship equipped skin theme IDs.
     *
     * @return an unmodifiable map of ship IDs to skin IDs; never null
     */
    public Map<String, String> getEquippedSkins() {
        return equippedSkins;
    }
}
