package shop;

import currency.PlayerAssets;
import currency.PlayerAssetsState;
import engine.Core;
import entity.ShipSkin;
import entity.ShipType;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Coordinates shop purchases, consumable use, skin selections and saving on the gameplay thread. */
public final class ShopController {
    public enum SaveStatus { NOT_NEEDED, SAVED, FAILED }

    public interface AssetSaver {
        void save(PlayerAssetsState state) throws IOException;
    }

    private final PlayerAssets assets;
    private final AssetSaver saver;
    private final PurchaseSystem purchases;
    private final Map<String, ShopProduct> productsById;
    private SaveStatus saveStatus = SaveStatus.NOT_NEEDED;

    public ShopController(PlayerAssets assets, List<ShopProduct> definitions, AssetSaver saver) {
        if (assets == null || definitions == null || saver == null) {
            throw new IllegalArgumentException("Shop dependencies cannot be null.");
        }
        this.assets = assets;
        this.saver = saver;
        Map<String, ShopProduct> indexed = new LinkedHashMap<>();
        for (ShopProduct product : definitions) {
            if (product == null) throw new IllegalArgumentException("Product cannot be null.");
            if (indexed.containsKey(product.getId())) {
                throw new IllegalArgumentException("Duplicate product: " + product.getId());
            }
            String requiredId = product.getRequiredUnlockId();
            // An earlier definition is required so prerequisite chains cannot cycle.
            if (requiredId != null && !indexed.containsKey(requiredId)) {
                throw new IllegalArgumentException("Prerequisite for " + product.getId()
                        + " must be listed earlier: " + requiredId);
            }
            indexed.put(product.getId(), product);
        }
        productsById = Collections.unmodifiableMap(indexed);
        purchases = new PurchaseSystem(assets, productsById);
    }

    public synchronized List<ShopProduct> getProducts() {
        return ShopProducts.visibleProducts(productsById.values(), assets.snapshot());
    }

    /** Current spendable Credits, without copying ownership or inventory. */
    public synchronized int getBalance() {
        return assets.getBalance();
    }

    /** Uses the same ship availability and saved ownership as the Shop. */
    public synchronized boolean isShipAvailable(ShipType type) {
        if (type == null) return false;
        ShopProduct product = productsById.get(ShopProduct.shipId(type));
        return product != null && product.getShipType() == type && purchases.isAvailable(product);
    }

    /** Returns whether a skin theme is owned (or included by default). */
    public synchronized boolean isSkinUnlocked(ShipSkin skin) {
        if (skin == null) return false;
        return skin.isAvailableByDefault() || assets.isUnlocked(skin.getId());
    }

    /** Returns whether the player can equip this skin on the given ship hull. */
    public synchronized boolean isSkinAvailableForShip(ShipType shipType, ShipSkin skin) {
        return shipType != null && skin != null
                && isShipAvailable(shipType)
                && skin.fits(shipType)
                && isSkinUnlocked(skin);
    }

    /** Returns all owned themes compatible with an available ship hull. */
    public synchronized List<ShipSkin> getAvailableSkinsForShip(ShipType shipType) {
        if (!isShipAvailable(shipType)) return List.of();
        List<ShipSkin> available = new ArrayList<>();
        for (ShipSkin skin : ShipSkin.compatibleWith(shipType)) {
            if (isSkinUnlocked(skin)) {
                available.add(skin);
            }
        }
        return Collections.unmodifiableList(available);
    }

    /** Returns the equipped skin for a ship hull, falling back to Default if none or unavailable. */
    public synchronized ShipSkin getEquippedSkin(ShipType shipType) {
        if (shipType == null) return ShipSkin.DEFAULT;
        ShipSkin skin = ShipSkin.fromId(assets.getEquippedSkinId(ShopProduct.shipId(shipType)));
        return skin != null && skin.fits(shipType) && isSkinUnlocked(skin) ? skin : ShipSkin.DEFAULT;
    }

    /**
     * Equips an owned, compatible skin theme for one ship hull without changing
     * any other ship's equipped selection, persisting the change when modified.
     */
    public synchronized boolean equipSkin(ShipType shipType, ShipSkin skin) {
        if (!isSkinAvailableForShip(shipType, skin)) {
            return false;
        }
        String targetSkinId = skin.isAvailableByDefault() ? null : skin.getId();
        if (assets.setEquippedSkin(ShopProduct.shipId(shipType), targetSkinId)) {
            saveLatestAssets();
        }
        return true;
    }

    /** Grants a non-purchase unlock (such as an achievement reward) and saves assets. */
    public synchronized boolean grantUnlock(String contentId) {
        if (!assets.grantUnlock(contentId)) {
            return false;
        }
        saveLatestAssets();
        return true;
    }

    public synchronized PlayerAssetsState snapshot() {
        return assets.snapshot();
    }

    /** Reward saves are tracked by CampaignRewards separately. */
    public synchronized SaveStatus getSaveStatus() {
        return saveStatus;
    }

    public synchronized PurchaseResult purchase(String productId) {
        PurchaseResult result = purchases.purchase(productId);
        if (result == PurchaseResult.SUCCESS) saveLatestAssets();
        return result;
    }

    /** Records a successful use of a consumable and saves the updated inventory. */
    public synchronized boolean consumeItem(String productId) {
        ShopProduct product = productsById.get(productId);
        if (product == null || ShopProducts.consumableTypeOf(product) == null || !assets.consumeItem(productId)) {
            return false;
        }
        saveLatestAssets();
        return true;
    }

    /** Retries saving the latest state without repeating a purchase or use. */
    public synchronized boolean retrySave() {
        return saveStatus != SaveStatus.FAILED || saveLatestAssets();
    }

    private boolean saveLatestAssets() {
        try {
            saver.save(assets.snapshot());
            saveStatus = SaveStatus.SAVED;
            return true;
        } catch (IOException | SecurityException exception) {
            saveStatus = SaveStatus.FAILED;
            Core.getLogger().warning("Asset save failed; runtime assets retained: " + exception);
            return false;
        }
    }
}
