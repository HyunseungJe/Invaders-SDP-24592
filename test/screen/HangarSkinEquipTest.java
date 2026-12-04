package screen;

import static org.junit.jupiter.api.Assertions.*;

import audio.AudioManager;
import campaign.CampaignUpgrades;
import currency.PlayerAssets;
import engine.Core;
import engine.DrawManager;
import engine.GameSettings;
import engine.GameState;
import entity.Ship;
import entity.ShipSkin;
import entity.ShipType;
import java.awt.Canvas;
import java.awt.Color;
import java.awt.event.KeyEvent;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import shop.PurchaseResult;
import shop.ShopController;
import shop.ShopTestFixtures;

class HangarSkinEquipTest {
    @TempDir Path temp;
    private final Canvas keySource = new Canvas();
    private PlayerAssets assets;
    private ShopTestFixtures.SaveFile saveFile;
    private ShopController controller;
    private ShopController previousCoreController;
    private boolean muted;

    @BeforeEach
    void setUp() throws Exception {
        muted = AudioManager.isMuted();
        AudioManager.setMuted(true);
        releaseKeys();
        assets = ShopTestFixtures.fundedAssets();
        saveFile = new ShopTestFixtures.SaveFile(Core.getFileManager(),
                temp.resolve("assets.properties"));
        controller = ShopTestFixtures.upgradeController(assets, saveFile);
        previousCoreController = setCoreShopController(controller);
    }

    @AfterEach
    void tearDown() throws Exception {
        releaseKeys();
        setCoreShopController(previousCoreController);
        AudioManager.setMuted(muted);
    }

    private static ShopController setCoreShopController(final ShopController replacement)
            throws Exception {
        Field field = Core.class.getDeclaredField("shopController");
        field.setAccessible(true);
        ShopController previous = (ShopController) field.get(null);
        field.set(null, replacement);
        return previous;
    }

    private void key(final int code, final boolean pressed) {
        KeyEvent event = new KeyEvent(keySource,
                pressed ? KeyEvent.KEY_PRESSED : KeyEvent.KEY_RELEASED,
                0, 0, code, KeyEvent.CHAR_UNDEFINED);
        if (pressed) {
            Core.getInputManager().keyPressed(event);
        } else {
            Core.getInputManager().keyReleased(event);
        }
    }

    private void releaseKeys() {
        for (int code = 0; code < 256; code++) {
            key(code, false);
        }
    }

    private void tap(final HangarScreen screen, final int code) {
        key(code, true);
        screen.processInput(true);
        key(code, false);
        screen.processInput(true);
    }

    @Test
    void hangarEquipsIndependentSkinsPerShipAndRejectsLockedShipsOrThemes() throws Exception {
        assertEquals(PurchaseResult.SUCCESS, controller.purchase(ShipSkin.SOLAR_FLARE.getId()));
        assertEquals(PurchaseResult.SUCCESS, controller.purchase(ShipSkin.CYBER_NEON.getId()));

        HangarScreen hangar = new HangarScreen(448, 520, 60, ShipType.STANDARD, controller);
        hangar.initialize();

        // Focused on ROW_SKIN initially; browse to SOLAR_FLARE and equip on Standard.
        tap(hangar, KeyEvent.VK_RIGHT);
        assertEquals(ShipSkin.SOLAR_FLARE, hangar.getPreviewSkin());
        tap(hangar, KeyEvent.VK_ENTER);
        assertEquals(ShipSkin.SOLAR_FLARE, controller.getEquippedSkin(ShipType.STANDARD));
        assertEquals(ShipSkin.DEFAULT, controller.getEquippedSkin(ShipType.TANK));

        // Try equipping locked ROYAL_VANGUARD on Standard -> rejected, Standard stays SOLAR_FLARE.
        tap(hangar, KeyEvent.VK_RIGHT);
        tap(hangar, KeyEvent.VK_RIGHT);
        assertEquals(ShipSkin.ROYAL_VANGUARD, hangar.getPreviewSkin());
        tap(hangar, KeyEvent.VK_SPACE);
        assertEquals(ShipSkin.SOLAR_FLARE, controller.getEquippedSkin(ShipType.STANDARD));
        assertFalse(hangar.buildView().feedbackPositive());

        // Switch to ROW_SHIP, move to Speedster (still locked) -> equip rejected.
        tap(hangar, KeyEvent.VK_UP);
        tap(hangar, KeyEvent.VK_RIGHT);
        assertEquals(ShipType.SPEEDSTER, hangar.getViewedShip());
        tap(hangar, KeyEvent.VK_DOWN);
        tap(hangar, KeyEvent.VK_RIGHT);
        tap(hangar, KeyEvent.VK_ENTER);
        assertEquals(ShipSkin.DEFAULT, controller.getEquippedSkin(ShipType.SPEEDSTER));
        assertFalse(hangar.buildView().feedbackPositive());

        // Switch to Heavy Tank and equip CYBER_NEON; Standard must stay SOLAR_FLARE.
        tap(hangar, KeyEvent.VK_UP);
        tap(hangar, KeyEvent.VK_RIGHT);
        assertEquals(ShipType.TANK, hangar.getViewedShip());
        assertEquals(ShipSkin.DEFAULT, hangar.getPreviewSkin());
        tap(hangar, KeyEvent.VK_DOWN);
        tap(hangar, KeyEvent.VK_RIGHT);
        tap(hangar, KeyEvent.VK_RIGHT);
        assertEquals(ShipSkin.CYBER_NEON, hangar.getPreviewSkin());
        tap(hangar, KeyEvent.VK_ENTER);
        assertEquals(ShipSkin.CYBER_NEON, controller.getEquippedSkin(ShipType.TANK));
        assertEquals(ShipSkin.SOLAR_FLARE, controller.getEquippedSkin(ShipType.STANDARD));

        // Default hull color row still works.
        Color beforeColor = ShipCustomization.getColor();
        tap(hangar, KeyEvent.VK_DOWN);
        tap(hangar, KeyEvent.VK_RIGHT);
        assertNotEquals(beforeColor, ShipCustomization.getColor());

        // Escape exits back to Hangar Menu.
        tap(hangar, KeyEvent.VK_ESCAPE);
        assertEquals(Destination.HANGAR_MENU, hangar.nextDestination);
        assertFalse(hangar.isRunning);
        assertTrue(Files.exists(saveFile.getPath()));
    }

    @Test
    void gameScreenAppliesEachShipsEquippedSkinWithoutAlteringStats() throws Exception {
        assertEquals(PurchaseResult.SUCCESS, controller.purchase(ShipSkin.SOLAR_FLARE.getId()));
        assertEquals(PurchaseResult.SUCCESS, controller.purchase(ShipSkin.CYBER_NEON.getId()));
        assertEquals(PurchaseResult.SUCCESS,
                controller.purchase(shop.ShopProduct.shipId(ShipType.SPEEDSTER)));

        assertTrue(controller.equipSkin(ShipType.STANDARD, ShipSkin.SOLAR_FLARE));
        assertTrue(controller.equipSkin(ShipType.TANK, ShipSkin.CYBER_NEON));

        Ship standardShip = createGameShip(ShipType.STANDARD);
        Ship speedsterShip = createGameShip(ShipType.SPEEDSTER);
        Ship tankShip = createGameShip(ShipType.TANK);

        assertEquals(ShipSkin.SOLAR_FLARE, standardShip.getSkin());
        assertEquals(ShipSkin.DEFAULT, speedsterShip.getSkin());
        assertEquals(ShipSkin.CYBER_NEON, tankShip.getSkin());

        assertEquals(ShipType.STANDARD.getSpeed(), standardShip.getSpeed());
        assertEquals(ShipType.SPEEDSTER.getSpeed(), speedsterShip.getSpeed());
        assertEquals(ShipType.TANK.getSpeed(), tankShip.getSpeed());
        assertEquals(ShipType.STANDARD.getShootingInterval(), standardShip.getShootingInterval());
        assertEquals(ShipType.SPEEDSTER.getShootingInterval(), speedsterShip.getShootingInterval());
        assertEquals(ShipType.TANK.getShootingInterval(), tankShip.getShootingInterval());
    }

    @Test
    void themedShipsAndHangarAndShopSkinsTabRenderWithoutErrors() throws Exception {
        assertEquals(PurchaseResult.SUCCESS, controller.purchase(ShipSkin.SOLAR_FLARE.getId()));
        assertTrue(controller.equipSkin(ShipType.STANDARD, ShipSkin.SOLAR_FLARE));

        DrawManager drawManager = Core.getDrawManager();
        HangarScreen hangar = new HangarScreen(448, 520, 60, ShipType.STANDARD, controller);
        hangar.initialize();
        drawManager.initDrawing(hangar);
        try {
            for (ShipType type : ShipType.values()) {
                for (ShipSkin skin : ShipSkin.values()) {
                    Ship ship = new Ship(120, 260, type);
                    ship.setSkin(skin);
                    drawManager.drawEntity(ship, 120, 260);
                    ship.triggerDamageFeedback();
                    ship.update();
                    drawManager.drawEntity(ship, 120, 260);
                }
            }

            drawManager.drawHangarCustomization(hangar, hangar.buildView());

            ShopScreen shopScreen = new ShopScreen(448, 520, 60, controller);
            shopScreen.initialize();
            // Switch tabs right to the Skins tab (Upgrades -> Ships -> Items -> Skins).
            for (int i = 0; i < 3; i++) {
                key(KeyEvent.VK_RIGHT, true);
                shopScreen.processInput(true);
                key(KeyEvent.VK_RIGHT, false);
                shopScreen.processInput(true);
            }
            java.util.List<shop.ShopProduct> skinProducts = controller.getProducts().stream()
                    .filter(p -> p.getCategory() == shop.ShopProduct.Category.SKIN)
                    .toList();
            drawManager.drawShop(shopScreen, new ShopScreen.View(
                    java.util.List.of(shop.ShopProduct.Category.values()),
                    shop.ShopProduct.Category.SKIN,
                    skinProducts,
                    skinProducts.size() - 1,
                    0,
                    controller.snapshot(),
                    "",
                    false,
                    controller.getSaveStatus()));

            // Buying the second theme (Cyber Neon) from the Skins tab works with one charge.
            key(KeyEvent.VK_DOWN, true);
            shopScreen.processInput(true);
            key(KeyEvent.VK_DOWN, false);
            shopScreen.processInput(true);
            int balanceBefore = assets.getBalance();
            key(KeyEvent.VK_ENTER, true);
            shopScreen.processInput(true);
            key(KeyEvent.VK_ENTER, false);
            shopScreen.processInput(true);
            assertTrue(controller.isSkinUnlocked(ShipSkin.CYBER_NEON));
            assertEquals(balanceBefore - ShipSkin.CYBER_NEON.getPrice(), assets.getBalance());
        } finally {
            drawManager.completeDrawing(hangar);
        }
    }

    private Ship createGameShip(final ShipType shipType) throws Exception {
        GameScreen game = GameScreenFixtures.gameScreen(
                new GameState(1, 0, shipType.getMaxLives(), 0, 0),
                new GameSettings(5, 4, 60, 2000),
                false,
                448,
                520,
                60,
                shipType,
                null,
                CampaignUpgrades.none());
        game.initialize();
        Field field = GameScreen.class.getDeclaredField("ship");
        field.setAccessible(true);
        return (Ship) field.get(game);
    }
}
