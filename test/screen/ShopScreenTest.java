package screen;

import audio.AudioManager;
import shop.PermanentUpgrade;
import currency.PlayerAssets;
import currency.PlayerAssetsState;
import shop.PurchaseResult;
import engine.Core;
import engine.FileManager;
import item.ConsumableType;
import java.awt.Canvas;
import java.awt.event.KeyEvent;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import shop.ShopController;
import shop.ShopProduct;
import shop.ShopProduct.Category;
import shop.ShopProducts;
import shop.ShopTestFixtures;
import static org.junit.jupiter.api.Assertions.*;

class ShopScreenTest {
    @TempDir
    Path temp;
    private final Canvas keySource = new Canvas();
    private boolean originalMuted;
    private FileManager files;
    private ShopTestFixtures.SaveFile saveFile;
    private PlayerAssets assets;
    private ShopController controller;
    private ShopScreen screen;

    @BeforeEach
    void setUp() {
        originalMuted = AudioManager.isMuted();
        AudioManager.setMuted(true);
        releaseAll();
        files = Core.getFileManager();
        saveFile = new ShopTestFixtures.SaveFile(files, temp.resolve("assets.properties"));
        assets = ShopTestFixtures.fundedAssets();
        controller = ShopTestFixtures.controller(assets, saveFile);
        screen = new ShopScreen(448, 520, 60, controller);
        screen.initialize();
    }

    @AfterEach
    void cleanUp() {
        releaseAll();
        AudioManager.setMuted(originalMuted);
    }

    private void key(int code, boolean down) {
        KeyEvent event = new KeyEvent(keySource,
                down ? KeyEvent.KEY_PRESSED : KeyEvent.KEY_RELEASED, 0, 0, code, KeyEvent.CHAR_UNDEFINED);
        if (down) Core.getInputManager().keyPressed(event);
        else Core.getInputManager().keyReleased(event);
    }

    private void releaseAll() {
        for (int code = 0; code < 256; code++) key(code, false);
    }

    private void tap(int code) {
        key(code, true);
        screen.processInput(true);
        key(code, false);
        screen.processInput(true);
    }

    private Object state(String fieldName) throws Exception {
        Field field = ShopScreen.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        return field.get(screen);
    }

    private Object selectedRow(Category category) throws Exception {
        return ((Map<?, ?>) state("selectedRows")).get(category);
    }

    private List<?> products(Category category) throws Exception {
        return (List<?>) ((Map<?, ?>) state("productsByCategory")).get(category);
    }

    @Test
    void heldConfirmOnEntryAndDuringDelayNeverBecomesAPurchase() {
        key(KeyEvent.VK_SPACE, true);
        screen.initialize();
        screen.processInput(false);
        for (int i = 0; i < 180; i++) screen.processInput(true);
        assertEquals(1000, assets.getBalance());
        key(KeyEvent.VK_SPACE, false);
        screen.processInput(true);
        key(KeyEvent.VK_SPACE, true);
        screen.processInput(false);
        screen.processInput(true);
        assertEquals(1000, assets.getBalance());
        key(KeyEvent.VK_SPACE, false);
        screen.processInput(true);
        tap(KeyEvent.VK_SPACE);
        assertEquals(900, assets.getBalance());
    }

    @Test
    void heldConfirmAndRepeatedKeyPressedEventsBuyExactlyOnce() {
        key(KeyEvent.VK_SPACE, true);
        for (int i = 0; i < 180; i++) {
            key(KeyEvent.VK_SPACE, true);
            screen.processInput(true);
        }
        assertEquals(900, assets.getBalance());
        assertTrue(assets.isUnlocked(ShopTestFixtures.UPGRADE));
        key(KeyEvent.VK_ENTER, true);
        screen.processInput(true);
        key(KeyEvent.VK_SPACE, false);
        screen.processInput(true);
        assertTrue(assets.isUnlocked(ShopTestFixtures.UPGRADE));
        key(KeyEvent.VK_ENTER, false);
        screen.processInput(true);
        tap(KeyEvent.VK_ENTER);
        assertTrue(assets.isUnlocked(ShopTestFixtures.UPGRADE));
        assertEquals(900, assets.getBalance());
    }

    @Test
    void permanentOwnershipDisablesAnotherPurchaseAndSnapshotRefreshes() throws Exception {
        tap(KeyEvent.VK_RIGHT);
        tap(KeyEvent.VK_SPACE);
        assertTrue(assets.isUnlocked(ShopTestFixtures.UNLOCK));
        assertEquals(500, assets.getBalance());
        byte[] saved = Files.readAllBytes(saveFile.getPath());
        tap(KeyEvent.VK_SPACE);
        assertEquals(PurchaseResult.ALREADY_AVAILABLE, state("lastResult"));
        assertEquals(500, ((PlayerAssetsState) state("assets")).getBalance());
        assertArrayEquals(saved, Files.readAllBytes(saveFile.getPath()));
    }

    @Test
    void rejectedPurchaseRefreshesDisplayedStateAndStaysInShop() throws Exception {
        assets.restore(new PlayerAssetsState(0, null, null));
        screen.isRunning = true;
        tap(KeyEvent.VK_SPACE);
        assertEquals(PurchaseResult.INSUFFICIENT_FUNDS, state("lastResult"));
        assertEquals(0, ((PlayerAssetsState) state("assets")).getBalance());
        assertTrue(screen.isRunning);
        assertFalse(Files.exists(saveFile.getPath()));
    }

    @Test
    void retryShortcutSavesWithoutAnotherPurchaseAndSurvivesReentry() throws Exception {
        Path save = saveFile.getPath();
        Path blocker = temp.resolve("blocker");
        Files.write(blocker, new byte[] { 1 });
        saveFile.setPath(blocker.resolve("save"));
        screen.isRunning = true;
        tap(KeyEvent.VK_SPACE);
        assertEquals(PurchaseResult.SUCCESS, state("lastResult"));
        assertTrue(screen.isRunning);
        assertEquals(ShopController.SaveStatus.FAILED, controller.getSaveStatus());
        screen = new ShopScreen(448, 520, 60, controller);
        screen.initialize();
        assertEquals(900, ((PlayerAssetsState) state("assets")).getBalance());
        tap(KeyEvent.VK_R);
        assertEquals(900, assets.getBalance());
        saveFile.setPath(save);
        tap(KeyEvent.VK_R);
        assertEquals(ShopController.SaveStatus.SAVED, controller.getSaveStatus());
        assertEquals(900, saveFile.load().getBalance());
        assertTrue(assets.isUnlocked(ShopTestFixtures.UPGRADE));
        assertEquals(Category.UPGRADE, state("category"));
        assertEquals(0, selectedRow(Category.UPGRADE));
    }

    @Test
    void emptyCatalogRemainsNavigableWithoutPurchaseOrSave() {
        ShopController empty = ShopTestFixtures.controller(assets, saveFile,
                java.util.Collections.<shop.ShopProduct>emptyList());
        screen = new ShopScreen(448, 520, 60, empty);
        screen.initialize();
        screen.isRunning = true;
        tap(KeyEvent.VK_DOWN);
        tap(KeyEvent.VK_SPACE);
        assertTrue(screen.isRunning);
        tap(KeyEvent.VK_ESCAPE);
        assertFalse(screen.isRunning);
        assertEquals(Destination.TITLE, screen.nextDestination);
        assertEquals(1000, assets.getBalance());
        assertFalse(Files.exists(saveFile.getPath()));
    }

    @Test
    void escapeReturnsToMenuWithoutResettingAssets() {
        tap(KeyEvent.VK_SPACE);
        screen = new ShopScreen(448, 520, 60, controller) {
            @Override protected void draw() { }
        };
        screen.initialize();
        screen.inputDelay = Core.getCooldown(0);
        key(KeyEvent.VK_ESCAPE, true);
        assertEquals(Destination.TITLE, screen.run());
        assertEquals(900, assets.getBalance());
        releaseAll();
        screen.initialize();
        screen.isRunning = true;
        tap(KeyEvent.VK_SPACE);
        tap(KeyEvent.VK_ESCAPE);
        assertFalse(screen.isRunning);
        assertEquals(Destination.TITLE, screen.nextDestination);
    }

    @Test
    void simultaneousNavigationAndConfirmationDoesNotAccidentallyBuy() {
        key(KeyEvent.VK_RIGHT, true);
        key(KeyEvent.VK_SPACE, true);
        screen.processInput(true);
        screen.processInput(true);
        assertEquals(1000, assets.getBalance());
        releaseAll();
        screen.processInput(true);
        tap(KeyEvent.VK_SPACE);
        assertEquals(500, assets.getBalance());
        assertTrue(assets.isUnlocked(ShopTestFixtures.UNLOCK));
    }

    @Test
    void idleFramesDoNotKeepReadingAssetSnapshots() {
        final int[] calls = { 0 };
        PlayerAssets counted = new PlayerAssets() {
            @Override public PlayerAssetsState snapshot() { calls[0]++; return super.snapshot(); }
        };
        ShopScreen idle = new ShopScreen(448, 520, 60, ShopTestFixtures.controller(counted, saveFile));
        idle.initialize();
        int initialCalls = calls[0];
        for (int i = 0; i < 600; i++) idle.processInput(true);
        assertEquals(initialCalls, calls[0]);
    }

    @Test
    void verticalBrowsingBuysTheSelectedProductAndEachTabRemembersItsPosition() throws Exception {
        controller = ShopTestFixtures.controller(assets, saveFile, ShopTestFixtures.previewProducts());
        screen = new ShopScreen(448, 520, 60, controller);
        screen.initialize();
        tap(KeyEvent.VK_DOWN);
        tap(KeyEvent.VK_S);
        tap(KeyEvent.VK_SPACE);
        assertEquals(1, PermanentUpgrade.RELOADER.getLevel(assets.snapshot()));
        assertEquals(900, assets.getBalance());
        tap(KeyEvent.VK_RIGHT);
        tap(KeyEvent.VK_DOWN);
        tap(KeyEvent.VK_SPACE);
        assertTrue(assets.isUnlocked("TEST_SHIP_B"));
        assertEquals(250, assets.getBalance());
        tap(KeyEvent.VK_LEFT);
        assertEquals(Category.UPGRADE, state("category"));
        assertEquals(2, selectedRow(Category.UPGRADE));
        tap(KeyEvent.VK_SPACE);
        assertEquals(2, PermanentUpgrade.RELOADER.getLevel(assets.snapshot()));
        assertEquals(0, assets.getBalance());
        tap(KeyEvent.VK_SPACE);
        assertEquals(PurchaseResult.INSUFFICIENT_FUNDS, state("lastResult"));
        tap(KeyEvent.VK_RIGHT);
        assertEquals(1, selectedRow(Category.UNLOCKABLE));
    }

    @Test
    void previewOpensOnUpgradesAndReloadsBothCatalogCategories() throws Exception {
        controller = ShopTestFixtures.controller(assets, saveFile, ShopTestFixtures.previewProducts());
        screen = new ShopScreen(448, 520, 60, controller);
        screen.initialize();
        assertEquals(Category.UPGRADE, state("category"));
        assertEquals(3, products(Category.UPGRADE).size());
        List<?> unlocks = products(Category.UNLOCKABLE);
        assertEquals(3, unlocks.size());
        assertEquals(ShopTestFixtures.UNLOCK, ((ShopProduct) unlocks.get(0)).getId());
        assertEquals("TEST_SHIP_B", ((ShopProduct) unlocks.get(1)).getId());
        assertEquals("TEST_SHIP_C", ((ShopProduct) unlocks.get(2)).getId());

        tap(KeyEvent.VK_SPACE);
        tap(KeyEvent.VK_RIGHT);
        tap(KeyEvent.VK_DOWN);
        tap(KeyEvent.VK_SPACE);
        PlayerAssets restored = new PlayerAssets();
        assertTrue(restored.restore(saveFile.load()));
        controller = ShopTestFixtures.controller(restored, saveFile, ShopTestFixtures.previewProducts());
        screen = new ShopScreen(448, 520, 60, controller);
        screen.initialize();

        assertEquals(250, restored.getBalance());
        assertEquals(1, PermanentUpgrade.HULL.getLevel(restored.snapshot()));
        assertTrue(restored.isUnlocked("TEST_SHIP_B"));
        assertFalse(restored.isUnlocked("TEST_SHIP_C"));
        assertEquals(3, products(Category.UPGRADE).size());
        assertEquals(3, products(Category.UNLOCKABLE).size());
        assertEquals("upgrade.hull.2", ((ShopProduct) products(Category.UPGRADE).get(0)).getId());
    }

    @Test
    void longCatalogScrollsToTheSelectedProductAndHeldKeysDoNotRepeat() throws Exception {
        List<ShopProduct> catalog = new ArrayList<>(ShopTestFixtures.products());
        for (int i = 1; i < 10; i++) {
            catalog.add(new ShopProduct("test.upgrade." + i, "Upgrade " + i, Category.UPGRADE, 100));
        }
        controller = ShopTestFixtures.controller(assets, saveFile, catalog);
        screen = new ShopScreen(448, 520, 60, controller);
        screen.initialize();
        for (int i = 0; i < 6; i++) tap(KeyEvent.VK_DOWN);
        assertEquals(6, selectedRow(Category.UPGRADE));
        assertEquals(1, state("firstVisible"));
        key(KeyEvent.VK_DOWN, true);
        for (int i = 0; i < 180; i++) screen.processInput(true);
        assertEquals(7, selectedRow(Category.UPGRADE));
        assertEquals(2, state("firstVisible"));
        assertEquals(1000, assets.getBalance());
        tap(KeyEvent.VK_ENTER);
        assertTrue(assets.isUnlocked("test.upgrade.7"));
    }

    @Test
    void missingCategoriesAreSkipped() throws Exception {
        controller = ShopTestFixtures.controller(assets, saveFile,
                java.util.Collections.singletonList(ShopTestFixtures.products().get(1)));
        screen = new ShopScreen(448, 520, 60, controller);
        screen.initialize();
        assertEquals(Category.UNLOCKABLE, state("category"));
        assertEquals(List.of(Category.UNLOCKABLE), state("categories"));
        tap(KeyEvent.VK_RIGHT);
        tap(KeyEvent.VK_DOWN);
        tap(KeyEvent.VK_SPACE);
        assertTrue(assets.isUnlocked(ShopTestFixtures.UNLOCK));
        assertEquals(Category.UNLOCKABLE, state("category"));
        assertEquals(0, selectedRow(Category.UNLOCKABLE));
    }

    @Test
    void contractRejectsInvalidArgumentsAndAllResultValuesHaveFeedback() {
        assertThrows(IllegalArgumentException.class, () -> new ShopScreen(0, 520, 60, controller));
        assertThrows(IllegalArgumentException.class, () -> new ShopScreen(448, -1, 60, controller));
        assertThrows(IllegalArgumentException.class, () -> new ShopScreen(448, 520, 0, controller));
        assertThrows(IllegalArgumentException.class, () -> new ShopScreen(448, 520, 60, null));
        for (PurchaseResult result : PurchaseResult.values()) {
            assertFalse(ShopScreen.resultMessage(result).isEmpty());
        }
    }

    @Test
    void unlocksTabAcceptsGenericPermanentContentWithoutShipSpecificRules() throws Exception {
        shop.ShopProduct bgm = new shop.ShopProduct("TEST_BGM", "BGM sample",
                shop.ShopProduct.Category.UNLOCKABLE, 250, "Sample permanent unlock.");
        controller = ShopTestFixtures.controller(assets, saveFile, java.util.Arrays.asList(
                ShopTestFixtures.products().get(0), bgm));
        screen = new ShopScreen(448, 520, 60, controller);
        screen.initialize();
        tap(KeyEvent.VK_RIGHT);
        tap(KeyEvent.VK_SPACE);
        assertTrue(assets.isUnlocked("TEST_BGM"));
        assertEquals(750, assets.getBalance());
        assertEquals(Category.UNLOCKABLE, state("category"));
    }

    @Test
    void consumablesCanBeBoughtRepeatedlyAndSaveTheirQuantity() throws Exception {
        ShopProduct item = ShopProducts.availableProducts().stream()
                .filter(product -> ShopProducts.consumableTypeOf(product) == ConsumableType.HYPERFIRE)
                .findFirst().orElseThrow();
        assertTrue(assets.restore(new PlayerAssetsState(2 * item.getPrice(), null, null)));
        controller = ShopTestFixtures.controller(assets, saveFile, List.of(item));
        screen = new ShopScreen(448, 520, 60, controller);
        screen.initialize();

        assertEquals(Category.CONSUMABLE, state("category"));
        tap(KeyEvent.VK_ENTER);
        assertEquals(PurchaseResult.SUCCESS, state("lastResult"));
        assertEquals(item.getPrice(), assets.getBalance());
        assertEquals(1, saveFile.load().getItemQuantities().get(item.getId()));
        tap(KeyEvent.VK_ENTER);
        assertEquals(PurchaseResult.SUCCESS, state("lastResult"));
        tap(KeyEvent.VK_ENTER);
        assertEquals(PurchaseResult.INSUFFICIENT_FUNDS, state("lastResult"));
        PlayerAssetsState saved = saveFile.load();
        assertEquals(0, saved.getBalance());
        assertEquals(2, saved.getItemQuantities().get(item.getId()));
        assertFalse(saved.getUnlockedContentIds().contains(item.getId()));
    }

    @Test
    void unregisteredConsumableCannotBePurchased() throws Exception {
        ShopProduct item = new ShopProduct("test.item", "Sample item", Category.CONSUMABLE, 50);
        controller = ShopTestFixtures.controller(assets, saveFile, List.of(item));
        screen = new ShopScreen(448, 520, 60, controller);
        screen.initialize();

        assertEquals(Category.CONSUMABLE, state("category"));
        tap(KeyEvent.VK_ENTER);

        assertEquals(PurchaseResult.PRODUCT_UNAVAILABLE, state("lastResult"));
        assertEquals(1000, assets.getBalance());
        assertFalse(assets.isUnlocked(item.getId()));
        assertTrue(assets.snapshot().getItemQuantities().isEmpty());
        assertFalse(Files.exists(saveFile.getPath()));
    }
}
