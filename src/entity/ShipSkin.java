package entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Shared cosmetic ship skin themes. Each theme uses one unlock ID and declares
 * the compatible ship hulls so both fleet-wide bundles and future
 * ship-exclusive skins share the same catalog, ownership, and Hangar flow.
 */
public enum ShipSkin {
    DEFAULT("skin.default", "Default",
            "Standard factory hull finish.",
            EnumSet.allOf(ShipType.class), UnlockSource.DEFAULT, "Included", 0),
    SOLAR_FLARE("skin.solar_flare", "Solar Flare",
            "Blazing solar armor with plasma vents.",
            EnumSet.allOf(ShipType.class), UnlockSource.SHOP, "Shop", 150),
    CYBER_NEON("skin.cyber_neon", "Cyber Neon",
            "Stealth midnight frame with neon synth trim.",
            EnumSet.allOf(ShipType.class), UnlockSource.SHOP, "Shop", 200),
    ROYAL_VANGUARD("skin.royal_vanguard", "Royal Vanguard",
            "Ceremonial cobalt hull with gilded crests.",
            EnumSet.allOf(ShipType.class), UnlockSource.SHOP, "Shop", 250),
    DREADNOUGHT("skin.dreadnought", "Dreadnought",
            "Salvaged boss armor with a blazing core.",
            EnumSet.allOf(ShipType.class), UnlockSource.ACHIEVEMENT, "Achievement: Final Boss Down", 0);

    /** How a skin theme is unlocked. */
    public enum UnlockSource {
        DEFAULT,
        SHOP,
        ACHIEVEMENT
    }

    private final String id;
    private final String name;
    private final String description;
    private final Set<ShipType> compatibleShips;
    private final UnlockSource unlockSource;
    private final String unlockSourceLabel;
    private final int price;

    ShipSkin(final String id, final String name, final String description,
            final Set<ShipType> compatibleShips, final UnlockSource unlockSource,
            final String unlockSourceLabel, final int price) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.compatibleShips = Collections.unmodifiableSet(EnumSet.copyOf(compatibleShips));
        this.unlockSource = unlockSource;
        this.unlockSourceLabel = unlockSourceLabel;
        this.price = price;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Set<ShipType> getCompatibleShips() {
        return compatibleShips;
    }

    public boolean fits(final ShipType shipType) {
        return shipType != null && compatibleShips.contains(shipType);
    }

    public String getFitsLabel() {
        return formatFitsLabel(compatibleShips);
    }

    public UnlockSource getUnlockSource() {
        return unlockSource;
    }

    public String getUnlockSourceLabel() {
        return unlockSourceLabel;
    }

    public int getPrice() {
        return price;
    }

    public boolean isAvailableByDefault() {
        return unlockSource == UnlockSource.DEFAULT;
    }

    public boolean isPurchasableInShop() {
        return unlockSource == UnlockSource.SHOP;
    }

    /** Formats compatibility for Shop and Hangar presentation. */
    public static String formatFitsLabel(final Set<ShipType> compatibleShips) {
        if (compatibleShips == null || compatibleShips.isEmpty()) {
            throw new IllegalArgumentException("At least one compatible ship type is required.");
        }
        if (compatibleShips.size() == ShipType.values().length) {
            return "Fits: All Ships";
        }
        StringBuilder builder = new StringBuilder("Fits: ");
        boolean first = true;
        for (ShipType type : ShipType.values()) {
            if (!compatibleShips.contains(type)) {
                continue;
            }
            if (!first) {
                builder.append(", ");
            }
            builder.append(type.getName());
            first = false;
        }
        return builder.toString();
    }

    /** Looks up a skin theme by its persistent ID, or null if unknown. */
    public static ShipSkin fromId(final String id) {
        if (id == null || id.trim().isEmpty()) {
            return null;
        }
        for (ShipSkin skin : values()) {
            if (skin.id.equals(id)) {
                return skin;
            }
        }
        return null;
    }

    /** Returns every skin theme compatible with the given hull, in display order. */
    public static List<ShipSkin> compatibleWith(final ShipType shipType) {
        if (shipType == null) {
            return List.of();
        }
        List<ShipSkin> result = new ArrayList<>();
        for (ShipSkin skin : values()) {
            if (skin.fits(shipType)) {
                result.add(skin);
            }
        }
        return Collections.unmodifiableList(result);
    }
}
