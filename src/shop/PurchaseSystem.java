package shop;

import currency.PlayerAssets;
import java.util.Map;
import shop.ShopProduct.Category;

/** Checks product availability and applies purchases to the player's assets. */
final class PurchaseSystem {
    private final PlayerAssets assets;
    private final Map<String, ShopProduct> productsById;

    PurchaseSystem(PlayerAssets assets, Map<String, ShopProduct> productsById) {
        this.assets = assets;
        this.productsById = productsById;
    }

    boolean isAvailable(ShopProduct product) {
        return product.getCategory() != Category.CONSUMABLE
                && (product.isAvailableByDefault() || assets.isUnlocked(product.getId()));
    }

    PurchaseResult purchase(String productId) {
        if (productId == null || productId.trim().isEmpty()) {
            return PurchaseResult.INVALID_PRODUCT_ID;
        }
        ShopProduct product = productsById.get(productId);
        if (product == null) {
            return PurchaseResult.UNKNOWN_PRODUCT;
        }
        if (product.getCategory() == Category.CONSUMABLE) {
            if (ShopProducts.consumableTypeOf(product) == null) return PurchaseResult.PRODUCT_UNAVAILABLE;
            return switch (assets.buyItem(productId, product.getPrice())) {
                case PURCHASED -> PurchaseResult.SUCCESS;
                case INSUFFICIENT_CURRENCY -> PurchaseResult.INSUFFICIENT_FUNDS;
                case QUANTITY_LIMIT_REACHED -> PurchaseResult.ITEM_LIMIT_REACHED;
            };
        }
        if (isAvailable(product)) {
            return PurchaseResult.ALREADY_AVAILABLE;
        }
        if (!product.isPurchasable()) {
            return PurchaseResult.PRODUCT_UNAVAILABLE;
        }

        for (String requiredId = product.getRequiredUnlockId(); requiredId != null;) {
            ShopProduct prerequisite = productsById.get(requiredId);
            if (!isAvailable(prerequisite)) return PurchaseResult.PREREQUISITE_NOT_MET;
            requiredId = prerequisite.getRequiredUnlockId();
        }

        return switch (assets.unlockWithCurrency(productId, product.getPrice())) {
            case UNLOCKED -> PurchaseResult.SUCCESS;
            case INSUFFICIENT_CURRENCY -> PurchaseResult.INSUFFICIENT_FUNDS;
            case UNLOCK_REJECTED -> PurchaseResult.UNLOCK_FAILED;
        };
    }
}
