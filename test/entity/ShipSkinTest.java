package entity;

import static org.junit.jupiter.api.Assertions.*;

import campaign.CampaignUpgrades;
import currency.PlayerAssets;
import currency.PlayerAssetsState;
import java.awt.Color;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import shop.PermanentUpgrade;
import vfx.ShipSprites;

class ShipSkinTest {

    @Test
    void fleetWideThemesFitAllThreeHullsUnderSingleId() {
        List<ShipSkin> themes = Arrays.stream(ShipSkin.values())
                .filter(skin -> !skin.isAvailableByDefault())
                .toList();

        assertFalse(themes.isEmpty(), "Expected at least one unlockable fleet-wide theme.");
        for (ShipSkin skin : themes) {
            assertEquals("Fits: All Ships", skin.getFitsLabel());
            assertEquals(EnumSet.allOf(ShipType.class), skin.getCompatibleShips());
            for (ShipType type : ShipType.values()) {
                assertTrue(skin.fits(type), skin.name() + " should fit " + type.name());
            }
            assertSame(skin, ShipSkin.fromId(skin.getId()));
        }
        assertTrue(ShipSkin.DEFAULT.isAvailableByDefault());
        assertEquals("Fits: All Ships", ShipSkin.DEFAULT.getFitsLabel());
        assertNull(ShipSkin.fromId("skin.unknown"));
        assertNull(ShipSkin.fromId("  "));
        assertNull(ShipSkin.fromId(null));
    }

    @Test
    void fitsLabelFormatSupportsFutureShipExclusiveSubsets() {
        assertEquals("Fits: All Ships",
                ShipSkin.formatFitsLabel(EnumSet.allOf(ShipType.class)));
        assertEquals("Fits: Speedster",
                ShipSkin.formatFitsLabel(EnumSet.of(ShipType.SPEEDSTER)));
        assertEquals("Fits: Standard Ship, Heavy Tank",
                ShipSkin.formatFitsLabel(EnumSet.of(ShipType.STANDARD, ShipType.TANK)));
        assertThrows(IllegalArgumentException.class,
                () -> ShipSkin.formatFitsLabel(EnumSet.noneOf(ShipType.class)));
    }

    @Test
    void everyThemeProvidesDistinct13x8HullSpecificArtwork() {
        for (ShipType type : ShipType.values()) {
            assertNull(ShipSprites.forShip(type, ShipSkin.DEFAULT));
            assertNull(ShipSprites.forShip(type, null));
        }

        List<ShipSkin> themes = Arrays.stream(ShipSkin.values())
                .filter(skin -> !skin.isAvailableByDefault())
                .toList();

        for (ShipSkin theme : themes) {
            Color[][] standard = ShipSprites.forShip(ShipType.STANDARD, theme);
            Color[][] speedster = ShipSprites.forShip(ShipType.SPEEDSTER, theme);
            Color[][] tank = ShipSprites.forShip(ShipType.TANK, theme);

            assertValidSpriteMatrix(standard, theme, ShipType.STANDARD);
            assertValidSpriteMatrix(speedster, theme, ShipType.SPEEDSTER);
            assertValidSpriteMatrix(tank, theme, ShipType.TANK);

            assertFalse(Arrays.deepEquals(standard, speedster),
                    theme + " Standard and Speedster hulls should have distinct artwork.");
            assertFalse(Arrays.deepEquals(standard, tank),
                    theme + " Standard and Heavy Tank hulls should have distinct artwork.");
            assertFalse(Arrays.deepEquals(speedster, tank),
                    theme + " Speedster and Heavy Tank hulls should have distinct artwork.");
        }

        for (ShipType type : ShipType.values()) {
            for (int i = 0; i < themes.size(); i++) {
                for (int j = i + 1; j < themes.size(); j++) {
                    Color[][] first = ShipSprites.forShip(type, themes.get(i));
                    Color[][] second = ShipSprites.forShip(type, themes.get(j));
                    assertFalse(Arrays.deepEquals(first, second),
                            type + " should have distinct artwork for " + themes.get(i)
                                    + " vs " + themes.get(j));
                }
            }
        }
    }

    @Test
    void equippingSkinsIsPurelyCosmeticAndDoesNotAlterStatsOrUpgrades() {
        PlayerAssets upgradedAssets = new PlayerAssets();
        upgradedAssets.restore(new PlayerAssetsState(
                0,
                Set.of(
                        PermanentUpgrade.HULL.getProductId(1),
                        PermanentUpgrade.HULL.getProductId(2),
                        PermanentUpgrade.ENGINE.getProductId(1),
                        PermanentUpgrade.RELOADER.getProductId(1)),
                Collections.emptyMap()));
        CampaignUpgrades upgrades = CampaignUpgrades.from(upgradedAssets.snapshot());

        for (ShipType type : ShipType.values()) {
            Ship baseline = new Ship(100, 200, type);
            upgrades.initializeShip(baseline);

            for (ShipSkin skin : ShipSkin.values()) {
                Ship skinned = new Ship(100, 200, type);
                upgrades.initializeShip(skinned);
                skinned.setSkin(skin);

                assertEquals(skin, skinned.getSkin());
                assertEquals(baseline.getSpeed(), skinned.getSpeed());
                assertEquals(baseline.getBaseSpeed(), skinned.getBaseSpeed());
                assertEquals(baseline.getMovementSpeed(), skinned.getMovementSpeed());
                assertEquals(baseline.getShootingInterval(), skinned.getShootingInterval());
                assertEquals(baseline.getBaseShootingInterval(), skinned.getBaseShootingInterval());
                assertEquals(baseline.getCurrentBulletType(), skinned.getCurrentBulletType());
                assertEquals(baseline.getWidth(), skinned.getWidth());
                assertEquals(baseline.getHeight(), skinned.getHeight());
                assertEquals(upgrades.getMaxLives(type), type.getMaxLives() + 2);
                assertEquals(baseline.getShipType().isShieldCapable(),
                        skinned.getShipType().isShieldCapable());
            }
        }
    }

    @Test
    void settingNullSkinIsRejected() {
        Ship ship = new Ship(100, 200, ShipType.STANDARD);
        assertThrows(IllegalArgumentException.class, () -> ship.setSkin(null));
    }

    private static void assertValidSpriteMatrix(final Color[][] sprite,
            final ShipSkin theme, final ShipType type) {
        assertNotNull(sprite, "Expected sprite matrix for " + theme + " / " + type);
        assertEquals(13, sprite.length, "Expected 13 columns for " + theme + " / " + type);
        int opaquePixels = 0;
        for (int x = 0; x < 13; x++) {
            assertEquals(8, sprite[x].length, "Expected 8 rows for " + theme + " / " + type);
            for (int y = 0; y < 8; y++) {
                if (sprite[x][y] != null) {
                    opaquePixels++;
                }
            }
        }
        assertTrue(opaquePixels > 20,
                "Expected recognizable hull pixels for " + theme + " / " + type);
    }
}
