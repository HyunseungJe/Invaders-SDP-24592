package shop;

import currency.PlayerAssetsState;
import entity.ShipSkin;
import entity.ShipType;
import item.ConsumableType;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import shop.ShopProduct.Category;

public final class ShopProducts {
    private ShopProducts() { }

    public static List<ShopProduct> availableProducts() {
        List<ShopProduct> products = new ArrayList<ShopProduct>();
        for (PermanentUpgrade upgrade : PermanentUpgrade.values()) {
            for (int level = 1; level <= upgrade.getMaxLevel(); level++) {
                products.add(new ShopProduct(upgrade.getProductId(level),
                        upgrade.getName() + " " + level + "/" + upgrade.getMaxLevel(),
                        Category.UPGRADE, upgrade.getPrice(level),
                        upgrade.getEffectName() + " " + upgrade.formatBonus(level) + ". Campaign.",
                        upgrade.getRequiredUnlockId(level)));
            }
        }
        for (ShipType ship : ShipType.values()) {
            boolean available = ship != ShipType.SPEEDSTER;
            products.add(ShopProduct.ship(ship, available, available ? 0 : 200));
        }
        products.add(new ShopProduct(ConsumableType.HYPERFIRE.getId(), "Hyperfire",
                Category.CONSUMABLE, 15, "Fire faster for 8 seconds."));
        products.add(new ShopProduct(ConsumableType.CLUSTER_GRENADE.getId(), "Cluster Grenade",
                Category.CONSUMABLE, 20, "Bursts into fragments."));
        for (ShipSkin skin : ShipSkin.values()) {
            if (!skin.isAvailableByDefault()) {
                products.add(ShopProduct.skin(skin));
            }
        }
        return Collections.unmodifiableList(products);
    }

    /** Returns the registered consumable for a product, or null for a missing or unmatched product. */
    public static ConsumableType consumableTypeOf(ShopProduct product) {
        return product != null && product.getCategory() == Category.CONSUMABLE
                ? ConsumableType.forId(product.getId()) : null;
    }

    /** Keep one entry per upgrade, advancing it only after a completed purchase. */
    static List<ShopProduct> visibleProducts(Collection<ShopProduct> products, PlayerAssetsState assets) {
        List<ShopProduct> visible = new ArrayList<ShopProduct>();
        for (ShopProduct product : products) {
            PermanentUpgrade upgrade = PermanentUpgrade.forProduct(product.getId());
            if (upgrade == null) {
                visible.add(product);
                continue;
            }
            int owned = upgrade.getLevel(assets);
            int next = Math.min(owned + 1, upgrade.getMaxLevel());
            if (!product.getId().equals(upgrade.getProductId(next))) continue;
            if (owned == upgrade.getMaxLevel()) {
                product = new ShopProduct(product.getId(), upgrade.getName() + " MAX",
                        product.getCategory(), product.getPrice(), product.getDescription(),
                        product.getRequiredUnlockId());
            }
            visible.add(product);
        }
        return Collections.unmodifiableList(visible);
    }
}
