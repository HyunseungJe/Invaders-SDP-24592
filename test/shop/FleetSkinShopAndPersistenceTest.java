package shop;

import static org.junit.jupiter.api.Assertions.*;

import currency.PlayerAssets;
import currency.PlayerAssetsState;
import engine.Core;
import engine.FileManager;
import entity.ShipSkin;
import entity.ShipType;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FleetSkinShopAndPersistenceTest {
    @TempDir Path temp;
    private FileManager files;
    private Path savePath;
    private ShopTestFixtures.SaveFile saveFile;
    private PlayerAssets assets;
    private ShopController controller;

    @BeforeEach
    void setUp() {
        files = Core.getFileManager();
        savePath = temp.resolve("assets.properties");
        saveFile = new ShopTestFixtures.SaveFile(files, savePath);
        assets = ShopTestFixtures.fundedAssets();
        controller = ShopTestFixtures.upgradeController(assets, saveFile);
    }

    @Test
    void shopCatalogExposesOneFleetWideEntryPerThemeWithFitsAndSourceMetadata() {
        List<ShopProduct> skinProducts = controller.getProducts().stream()
                .filter(product -> product.getCategory() == ShopProduct.Category.SKIN)
                .toList();

        List<ShipSkin> expectedThemes = List.of(
                ShipSkin.SOLAR_FLARE,
                ShipSkin.CYBER_NEON,
                ShipSkin.ROYAL_VANGUARD,
                ShipSkin.DREADNOUGHT);
        assertEquals(expectedThemes.size(), skinProducts.size());

        for (int i = 0; i < expectedThemes.size(); i++) {
            ShipSkin theme = expectedThemes.get(i);
            ShopProduct product = skinProducts.get(i);
            assertEquals(theme.getId(), product.getId());
            assertEquals(theme.getName(), product.getName());
            assertEquals(theme.getPrice(), product.getPrice());
            assertEquals(theme, product.getShipSkin());
            assertEquals("Fits: All Ships", product.getFitsLabel());
            assertEquals(theme.getUnlockSource(), product.getUnlockSource());
            assertEquals(theme.getUnlockSourceLabel(), product.getUnlockSourceLabel());
            assertEquals(theme.isPurchasableInShop(), product.isPurchasable());
            for (ShipType ship : ShipType.values()) {
                assertTrue(product.fits(ship));
            }
        }
        ShopProduct reward = skinProducts.get(skinProducts.size() - 1);
        assertEquals(ShipSkin.UnlockSource.ACHIEVEMENT, reward.getUnlockSource());
        assertEquals("Achievement: Final Boss Down", reward.getUnlockSourceLabel());
        assertFalse(reward.isPurchasable());
    }

    @Test
    void singlePurchaseUnlocksEntireFleetBundleAndNeverChargesTwice() throws Exception {
        int initialBalance = assets.getBalance();
        assertEquals(PurchaseResult.SUCCESS, controller.purchase(ShipSkin.SOLAR_FLARE.getId()));
        assertEquals(initialBalance - ShipSkin.SOLAR_FLARE.getPrice(), assets.getBalance());
        assertTrue(controller.isSkinUnlocked(ShipSkin.SOLAR_FLARE));
        assertTrue(controller.isSkinAvailableForShip(ShipType.STANDARD, ShipSkin.SOLAR_FLARE));
        assertTrue(controller.isSkinAvailableForShip(ShipType.TANK, ShipSkin.SOLAR_FLARE));
        assertFalse(controller.isSkinAvailableForShip(ShipType.SPEEDSTER, ShipSkin.SOLAR_FLARE));

        byte[] written = Files.readAllBytes(savePath);
        assertEquals(PurchaseResult.ALREADY_AVAILABLE,
                controller.purchase(ShipSkin.SOLAR_FLARE.getId()));
        assertEquals(initialBalance - ShipSkin.SOLAR_FLARE.getPrice(), assets.getBalance());
        assertArrayEquals(written, Files.readAllBytes(savePath));
    }

    @Test
    void alreadyOwnedThemeAutomaticallyBecomesAvailableOnShipUnlockedLater() {
        assertFalse(controller.isShipAvailable(ShipType.SPEEDSTER));
        assertEquals(PurchaseResult.SUCCESS, controller.purchase(ShipSkin.CYBER_NEON.getId()));
        int balanceAfterSkin = assets.getBalance();

        assertFalse(controller.isSkinAvailableForShip(ShipType.SPEEDSTER, ShipSkin.CYBER_NEON));
        assertFalse(controller.equipSkin(ShipType.SPEEDSTER, ShipSkin.CYBER_NEON));
        assertTrue(controller.getAvailableSkinsForShip(ShipType.SPEEDSTER).isEmpty());

        assertEquals(PurchaseResult.SUCCESS,
                controller.purchase(ShopProduct.shipId(ShipType.SPEEDSTER)));
        assertEquals(balanceAfterSkin - 200, assets.getBalance());

        assertTrue(controller.isShipAvailable(ShipType.SPEEDSTER));
        assertTrue(controller.isSkinAvailableForShip(ShipType.SPEEDSTER, ShipSkin.CYBER_NEON));
        assertTrue(controller.getAvailableSkinsForShip(ShipType.SPEEDSTER)
                .contains(ShipSkin.CYBER_NEON));
        assertTrue(controller.equipSkin(ShipType.SPEEDSTER, ShipSkin.CYBER_NEON));
        assertEquals(ShipSkin.CYBER_NEON, controller.getEquippedSkin(ShipType.SPEEDSTER));
        assertEquals(balanceAfterSkin - 200, assets.getBalance());
    }

    @Test
    void perShipEquippedSelectionsAreIndependentAndPersistAcrossRestart() throws Exception {
        assertEquals(PurchaseResult.SUCCESS, controller.purchase(ShipSkin.SOLAR_FLARE.getId()));
        assertEquals(PurchaseResult.SUCCESS, controller.purchase(ShipSkin.CYBER_NEON.getId()));
        assertEquals(PurchaseResult.SUCCESS,
                controller.purchase(ShopProduct.shipId(ShipType.SPEEDSTER)));

        assertTrue(controller.equipSkin(ShipType.STANDARD, ShipSkin.SOLAR_FLARE));
        assertTrue(controller.equipSkin(ShipType.TANK, ShipSkin.CYBER_NEON));

        assertEquals(ShipSkin.SOLAR_FLARE, controller.getEquippedSkin(ShipType.STANDARD));
        assertEquals(ShipSkin.CYBER_NEON, controller.getEquippedSkin(ShipType.TANK));
        assertEquals(ShipSkin.DEFAULT, controller.getEquippedSkin(ShipType.SPEEDSTER));

        assertTrue(controller.equipSkin(ShipType.STANDARD, ShipSkin.DEFAULT));
        assertEquals(ShipSkin.DEFAULT, controller.getEquippedSkin(ShipType.STANDARD));
        assertEquals(ShipSkin.CYBER_NEON, controller.getEquippedSkin(ShipType.TANK));
        assertFalse(assets.snapshot().getUnlockedContentIds().contains(ShipSkin.DEFAULT.getId()));

        assertTrue(controller.equipSkin(ShipType.STANDARD, ShipSkin.SOLAR_FLARE));
        assertTrue(controller.equipSkin(ShipType.SPEEDSTER, ShipSkin.SOLAR_FLARE));

        PlayerAssetsState reloadedState = saveFile.load();
        PlayerAssets restartedAssets = new PlayerAssets();
        assertTrue(restartedAssets.restore(reloadedState));
        ShopController restartedShop = ShopTestFixtures.upgradeController(restartedAssets, saveFile);

        assertTrue(restartedShop.isSkinUnlocked(ShipSkin.SOLAR_FLARE));
        assertTrue(restartedShop.isSkinUnlocked(ShipSkin.CYBER_NEON));
        assertFalse(restartedShop.isSkinUnlocked(ShipSkin.ROYAL_VANGUARD));
        assertEquals(ShipSkin.SOLAR_FLARE, restartedShop.getEquippedSkin(ShipType.STANDARD));
        assertEquals(ShipSkin.SOLAR_FLARE, restartedShop.getEquippedSkin(ShipType.SPEEDSTER));
        assertEquals(ShipSkin.CYBER_NEON, restartedShop.getEquippedSkin(ShipType.TANK));
    }

    @Test
    void unownedSkinCannotBeEquippedAndDoesNotWriteSave() throws Exception {
        assertFalse(controller.equipSkin(ShipType.STANDARD, ShipSkin.ROYAL_VANGUARD));
        assertEquals(ShipSkin.DEFAULT, controller.getEquippedSkin(ShipType.STANDARD));
        assertFalse(Files.exists(savePath));
    }

    @Test
    void achievementSourcedAndShipExclusiveSkinContractsWorkThroughSharedSystem() throws Exception {
        ShopProduct bossTheme = ShopProduct.skin(
                "skin.boss_series",
                "Boss Series",
                EnumSet.allOf(ShipType.class),
                ShipSkin.UnlockSource.ACHIEVEMENT,
                "Achievement: Stage 8 Boss",
                0,
                "Awarded for defeating the Stage 8 boss.");
        ShopProduct exclusiveSkin = ShopProduct.skin(
                "skin.speedster_ace",
                "Speedster Ace",
                EnumSet.of(ShipType.SPEEDSTER),
                ShipSkin.UnlockSource.SHOP,
                "Shop",
                120,
                "Exclusive to Speedster.");

        assertFalse(bossTheme.isPurchasable());
        assertEquals("Fits: All Ships", bossTheme.getFitsLabel());
        assertEquals(ShipSkin.UnlockSource.ACHIEVEMENT, bossTheme.getUnlockSource());
        assertEquals("Achievement: Stage 8 Boss", bossTheme.getUnlockSourceLabel());

        assertTrue(exclusiveSkin.isPurchasable());
        assertEquals("Fits: Speedster", exclusiveSkin.getFitsLabel());
        assertTrue(exclusiveSkin.fits(ShipType.SPEEDSTER));
        assertFalse(exclusiveSkin.fits(ShipType.STANDARD));
        assertFalse(exclusiveSkin.fits(ShipType.TANK));

        List<ShopProduct> catalog = new ArrayList<>(ShopProducts.availableProducts());
        catalog.add(bossTheme);
        catalog.add(exclusiveSkin);
        ShopController customShop = ShopTestFixtures.controller(assets, saveFile, catalog);

        int balanceBefore = assets.getBalance();
        assertEquals(PurchaseResult.PRODUCT_UNAVAILABLE, customShop.purchase(bossTheme.getId()));
        assertEquals(balanceBefore, assets.getBalance());
        assertFalse(assets.isUnlocked(bossTheme.getId()));

        assertTrue(customShop.grantUnlock(bossTheme.getId()));
        assertEquals(balanceBefore, assets.getBalance());
        assertTrue(assets.isUnlocked(bossTheme.getId()));
        assertTrue(saveFile.load().getUnlockedContentIds().contains(bossTheme.getId()));
        assertFalse(customShop.grantUnlock(bossTheme.getId()));
    }

    @Test
    void saveLoaderSupportsLegacySavesWithoutEquippedSkinsAndRejectsMalformedEntries()
            throws Exception {
        Path legacyPath = temp.resolve("legacy.properties");
        Files.writeString(legacyPath,
                "version=1\nbalance=350\nunlockedContentIds=ship.speedster,skin.solar_flare\nitemQuantities=\n",
                StandardCharsets.UTF_8);
        PlayerAssetsState legacy = files.loadPlayerAssets(legacyPath);
        assertEquals(350, legacy.getBalance());
        assertEquals(Set.of("ship.speedster", "skin.solar_flare"),
                legacy.getUnlockedContentIds());
        assertTrue(legacy.getEquippedSkins().isEmpty());

        Path duplicateShipPath = temp.resolve("duplicate-skin.properties");
        Files.writeString(duplicateShipPath,
                "version=1\nbalance=100\nunlockedContentIds=\nitemQuantities=\n"
                        + "equippedSkins=ship.standard:skin.solar_flare,ship.standard:skin.cyber_neon\n",
                StandardCharsets.UTF_8);
        IOException dupEx = assertThrows(IOException.class,
                () -> files.loadPlayerAssets(duplicateShipPath));
        assertTrue(dupEx.getMessage().contains("Duplicate ship ID found in equippedSkins"));

        Path missingDelimiterPath = temp.resolve("bad-format.properties");
        Files.writeString(missingDelimiterPath,
                "version=1\nbalance=100\nunlockedContentIds=\nitemQuantities=\n"
                        + "equippedSkins=ship.standard\n",
                StandardCharsets.UTF_8);
        IOException fmtEx = assertThrows(IOException.class,
                () -> files.loadPlayerAssets(missingDelimiterPath));
        assertTrue(fmtEx.getMessage().contains("Malformed equipped skin entry"));

        Path blankSkinPath = temp.resolve("blank-skin.properties");
        Files.writeString(blankSkinPath,
                "version=1\nbalance=100\nunlockedContentIds=\nitemQuantities=\n"
                        + "equippedSkins=ship.standard:\n",
                StandardCharsets.UTF_8);
        IOException blankEx = assertThrows(IOException.class,
                () -> files.loadPlayerAssets(blankSkinPath));
        assertTrue(blankEx.getMessage().contains("Malformed equipped skin entry"));

        PlayerAssetsState roundTrip = new PlayerAssetsState(
                420,
                Set.of("skin.solar_flare"),
                Collections.emptyMap(),
                Map.of("ship.standard", "skin.solar_flare"));
        files.savePlayerAssets(roundTrip, savePath);
        PlayerAssetsState loaded = files.loadPlayerAssets(savePath);
        assertEquals(Map.of("ship.standard", "skin.solar_flare"), loaded.getEquippedSkins());
    }

    @Test
    void equipSaveFailureRetainsSelectionAndCanBeRetried() throws Exception {
        assertEquals(PurchaseResult.SUCCESS, controller.purchase(ShipSkin.SOLAR_FLARE.getId()));
        Path blockingDir = temp.resolve("blocked");
        Files.createDirectory(blockingDir);
        saveFile.setPath(blockingDir);

        assertTrue(controller.equipSkin(ShipType.STANDARD, ShipSkin.SOLAR_FLARE));
        assertEquals(ShipSkin.SOLAR_FLARE, controller.getEquippedSkin(ShipType.STANDARD));
        assertEquals(ShopController.SaveStatus.FAILED, controller.getSaveStatus());

        saveFile.setPath(savePath);
        assertTrue(controller.retrySave());
        assertEquals(ShopController.SaveStatus.SAVED, controller.getSaveStatus());
        assertEquals(ShipSkin.SOLAR_FLARE.getId(),
                saveFile.load().getEquippedSkins().get(ShopProduct.shipId(ShipType.STANDARD)));
    }
}
