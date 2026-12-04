package shop;

import entity.ShipSkin;
import entity.ShipSkin.UnlockSource;
import entity.ShipType;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/** Immutable details of a shop product. */
public final class ShopProduct {
    public enum Category {
        UPGRADE("Upgrades", "Permanent stat upgrade"),
        UNLOCKABLE("Unlocks", "Permanent unlock"),
        CONSUMABLE("Items", "Consumable item"),
        SKIN("Skins", "Ship skin theme");

        private final String label;
        private final String defaultDescription;

        Category(String label, String defaultDescription) {
            this.label = label;
            this.defaultDescription = defaultDescription;
        }

        public String getLabel() {
            return label;
        }
    }

    private final String id;
    private final String name;
    private final Category category;
    private final int price;
    private final String description;
    private final String requiredUnlockId;
    private final ShipType shipType;
    private final boolean availableByDefault;
    private final ShipSkin shipSkin;
    private final Set<ShipType> compatibleShips;
    private final UnlockSource unlockSource;
    private final String unlockSourceLabel;

    public ShopProduct(String id, String name, Category category, int price) {
        this(id, name, category, price, category == null ? null : category.defaultDescription);
    }

    public ShopProduct(String id, String name, Category category, int price,
            String description) {
        this(id, name, category, price, description, null);
    }

    public ShopProduct(String id, String name, Category category, int price,
            String description, String requiredUnlockId) {
        this(id, name, category, price, description, requiredUnlockId, null, false,
                null, Collections.emptySet(), null, null);
    }

    private ShopProduct(String id, String name, Category category, int price,
            String description, String requiredUnlockId, ShipType shipType,
            boolean availableByDefault, ShipSkin shipSkin, Set<ShipType> compatibleShips,
            UnlockSource unlockSource, String unlockSourceLabel) {
        if (requiredUnlockId != null && (requiredUnlockId.trim().isEmpty()
                || requiredUnlockId.equals(id))) {
            throw new IllegalArgumentException("Prerequisite must be a different, nonblank unlock ID.");
        }
        boolean zeroPriceExpected = availableByDefault || unlockSource == UnlockSource.ACHIEVEMENT;
        if (id == null || id.trim().isEmpty() || name == null
                || name.trim().isEmpty() || category == null
                || (zeroPriceExpected ? price != 0 : price <= 0)
                || description == null || description.trim().isEmpty()) {
            throw new IllegalArgumentException("Product requires an ID, name, category, price and description.");
        }
        this.id = id;
        this.name = name;
        this.category = category;
        this.price = price;
        this.description = description;
        this.requiredUnlockId = requiredUnlockId;
        this.shipType = shipType;
        this.availableByDefault = availableByDefault;
        this.shipSkin = shipSkin;
        this.compatibleShips = compatibleShips == null || compatibleShips.isEmpty()
                ? Collections.emptySet()
                : Collections.unmodifiableSet(EnumSet.copyOf(compatibleShips));
        this.unlockSource = unlockSource;
        this.unlockSourceLabel = unlockSourceLabel;
    }

    /** Default availability does not grant or persist permanent ownership. */
    public static ShopProduct ship(ShipType type, boolean availableByDefault, int price) {
        if (type == null) throw new IllegalArgumentException("Ship type is required.");
        return new ShopProduct(shipId(type),
                type.getName(), Category.UNLOCKABLE, price,
                availableByDefault ? "Select in Hangar." : "Unlock for Hangar.", null,
                type, availableByDefault, null, Collections.emptySet(), null, null);
    }

    /** Creates one Shop catalog entry for a themed skin bundle. */
    public static ShopProduct skin(ShipSkin skin) {
        if (skin == null) throw new IllegalArgumentException("Ship skin is required.");
        return new ShopProduct(skin.getId(), skin.getName(), Category.SKIN, skin.getPrice(),
                skin.getDescription(), null, null, skin.isAvailableByDefault(),
                skin, skin.getCompatibleShips(), skin.getUnlockSource(), skin.getUnlockSourceLabel());
    }

    /**
     * Creates a Shop catalog entry for a skin theme with explicit compatibility
     * and unlock source (supports both fleet-wide and ship-exclusive skins, as
     * well as Shop and Achievement unlock sources).
     */
    public static ShopProduct skin(String id, String name, Set<ShipType> compatibleShips,
            UnlockSource unlockSource, String unlockSourceLabel, int price, String description) {
        if (compatibleShips == null || compatibleShips.isEmpty()) {
            throw new IllegalArgumentException("Skin must be compatible with at least one ship.");
        }
        if (unlockSource == null || unlockSourceLabel == null || unlockSourceLabel.trim().isEmpty()) {
            throw new IllegalArgumentException("Skin requires an unlock source and label.");
        }
        return new ShopProduct(id, name, Category.SKIN, price, description, null, null,
                unlockSource == UnlockSource.DEFAULT, ShipSkin.fromId(id),
                compatibleShips, unlockSource, unlockSourceLabel);
    }

    public static String shipId(ShipType type) {
        return "ship." + type.name().toLowerCase(Locale.ROOT);
    }

    public ShipType getShipType() {
        return shipType;
    }

    public ShipSkin getShipSkin() {
        return shipSkin;
    }

    public Set<ShipType> getCompatibleShips() {
        return compatibleShips;
    }

    public boolean fits(ShipType type) {
        return type != null && compatibleShips.contains(type);
    }

    public String getFitsLabel() {
        return compatibleShips.isEmpty() ? null : ShipSkin.formatFitsLabel(compatibleShips);
    }

    public UnlockSource getUnlockSource() {
        return unlockSource;
    }

    public String getUnlockSourceLabel() {
        return unlockSourceLabel;
    }

    /** True when the product can be bought with Credits in the Shop. */
    public boolean isPurchasable() {
        return !availableByDefault && unlockSource != UnlockSource.ACHIEVEMENT;
    }

    public boolean isAvailableByDefault() {
        return availableByDefault;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Category getCategory() {
        return category;
    }

    public int getPrice() {
        return price;
    }

    public String getDescription() {
        return description;
    }

    public String getRequiredUnlockId() {
        return requiredUnlockId;
    }
}
