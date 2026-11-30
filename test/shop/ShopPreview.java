package shop;

import screen.Destination;

import audio.AudioManager;
import currency.PlayerAssets;
import currency.PlayerAssetsState;
import shop.ShopProduct.Category;
import engine.Core;
import engine.DrawManager;
import engine.FileManager;
import engine.Frame;
import engine.GameColors;
import java.awt.Canvas;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import screen.ShopScreen;
import javax.swing.JOptionPane;

/** Runs the shop with sample products and an isolated save file. */
public final class ShopPreview {
    private static final Canvas KEY_SOURCE = new Canvas();
    private static final String SAMPLE_ITEM = "preview.hyperfire";
    private static Path output;

    private ShopPreview() { }

    public static void main(String[] args) throws Exception {
        boolean smoke = args.length > 0 && "--smoke".equals(args[0]);
        output = Files.createTempDirectory(smoke ? "shop-smoke-" : "shop-preview-");
        System.out.println("Preview files: " + output);
        FileManager files = Core.getFileManager();
        ShopTestFixtures.SaveFile saveFile = new ShopTestFixtures.SaveFile(files,
                output.resolve("assets.properties"));
        boolean originalMuted = AudioManager.isMuted();
        AudioManager.setMuted(true);
        Frame frame = new Frame(448, 520);
        frame.setTitle("Shop preview - sample products only");
        Core.getDrawManager().setFrame(frame);
        try {
            PlayerAssets assets = new PlayerAssets();
            assets.restore(new PlayerAssetsState(1000, null, Map.of(SAMPLE_ITEM, 2)));
            List<ShopProduct> products = new ArrayList<>(ShopTestFixtures.previewProducts());
            products.add(new ShopProduct(SAMPLE_ITEM, "Hyperfire", Category.CONSUMABLE, 75,
                    "Temporarily reduces the time between shots for eight seconds."));
            ShopController controller = ShopTestFixtures.controller(assets, saveFile, products);
            if (smoke) {
                smoke(frame, assets, controller, files, saveFile);
            } else {
                int choice;
                do {
                    Destination result = frame.setScreen(new ShopScreen(
                            frame.getWidth(), frame.getHeight(), 60, controller));
                    check(result == Destination.TITLE, "Return contract");
                    System.out.println("Returned Main Menu destination: " + result);
                    releaseKeys();
                    choice = JOptionPane.showOptionDialog(frame,
                            "Shop returned destination " + result + ". Reopen with the same assets?",
                            "Shop preview", JOptionPane.DEFAULT_OPTION,
                            JOptionPane.INFORMATION_MESSAGE, null,
                            new String[] { "Reopen shop", "Close preview" }, "Reopen shop");
                } while (choice == 0);
            }
            System.out.println("Preview artifacts: " + output);
        } finally {
            releaseKeys();
            AudioManager.setMuted(originalMuted);
            frame.dispose();
        }
    }

    private static void smoke(Frame frame, PlayerAssets assets, ShopController shop, FileManager files,
            ShopTestFixtures.SaveFile saveFile)
            throws Exception {
        int space = KeyEvent.VK_SPACE;
        int down = KeyEvent.VK_DOWN;
        int right = KeyEvent.VK_RIGHT;
        int escape = KeyEvent.VK_ESCAPE;
        int retry = KeyEvent.VK_R;
        run(frame, shop, new int[] {0, space, space, space, 0, right, 0, space, 0, space, 0, escape},
                new String[] {"01-products", "02-upgrade", null, null, null, null, null,
                    "03-permanent", null, "04-already-owned", null, null});
        check(assets.getBalance() == 400, "Both purchase paths and held confirmation");
        check(PermanentUpgrade.HULL.getLevel(assets.snapshot()) == 1, "One upgrade tier");
        check(assets.isUnlocked(ShopTestFixtures.UNLOCK), "Permanent ownership");
        Path save = saveFile.getPath();
        byte[] saved = Files.readAllBytes(save);

        Path blocker = output.resolve("not-a-directory");
        Files.write(blocker, new byte[] {1});
        saveFile.setPath(blocker.resolve("assets.properties"));
        run(frame, shop, new int[] {0, space, space, 0, escape},
                new String[] {null, "05-save-failed", null, null, null});
        check(assets.getBalance() == 150 && PermanentUpgrade.HULL.getLevel(assets.snapshot()) == 2,
                "Failed save retains completed purchase");
        check(Arrays.equals(saved, Files.readAllBytes(save)), "Previous save preserved");
        saveFile.setPath(save);
        run(frame, shop, new int[] {0, retry, retry, 0, escape},
                new String[] {"06-reentry-pending", "07-retry-saved", null, null, null});
        check(shop.getSaveStatus() == ShopController.SaveStatus.SAVED, "Retry saves");
        PlayerAssetsState restored = saveFile.load();
        check(restored.getBalance() == 150
                && PermanentUpgrade.HULL.getLevel(restored) == 2
                && restored.getUnlockedContentIds().contains(ShopTestFixtures.UNLOCK), "Reload both assets");

        run(frame, ShopTestFixtures.controller(assets, saveFile, java.util.Collections.<ShopProduct>emptyList()),
                new int[] {0, space, 0, escape}, new String[] {"08-empty", null, null, null});
        run(frame, ShopTestFixtures.controller(new PlayerAssets(), saveFile),
                new int[] {0, space, 0, escape}, new String[] {null, "09-insufficient", null, null});

        List<ShopProduct> many = new ArrayList<ShopProduct>();
        for (int i = 0; i < 10; i++) {
            many.add(new ShopProduct("TEST_" + i, "Sample product with a very long readable name " + i,
                    Category.UPGRADE, 100, "A longer product description that wraps across lines in the "
                            + "selected product panel while the price and purchase controls stay visible."));
        }
        int[] scrollKeys = new int[16];
        String[] scrollCaptures = new String[scrollKeys.length];
        scrollCaptures[0] = "10-long-labels";
        for (int step = 1; step < scrollKeys.length - 1; step += 2) scrollKeys[step] = down;
        scrollCaptures[13] = "11-scroll";
        scrollKeys[15] = escape;
        run(frame, ShopTestFixtures.controller(assets, saveFile, many),
                scrollKeys, scrollCaptures);

        run(frame, ShopTestFixtures.controller(ShopTestFixtures.fundedAssets(), saveFile,
                        ShopTestFixtures.previewProducts()),
                new int[] {0, down, 0, right, 0, down, 0, KeyEvent.VK_LEFT, 0, escape},
                new String[] {"12-catalog-tabs", "13-upgrade-details", null, null, null,
                    "14-unlock-details", null, "15-remembered-product", null, null});

        run(frame, shop, new int[] {0, KeyEvent.VK_LEFT, 0, space, 0, escape},
                new String[] {null, "16-sample-item", null, null, null, null});
        check(assets.getBalance() == 150 && !assets.isUnlocked(SAMPLE_ITEM)
                && assets.snapshot().getItemQuantities().get(SAMPLE_ITEM) == 2, "Sample item stays preview-only");
        System.out.println("SMOKE PASSED: purchases, held input, rejection, save retry,"
                + " reentry, reload, empty catalog, tab navigation, scrolling and Escape.");
    }

    private static void run(Frame frame, ShopController controller, final int[] keys, final String[] captures) {
        releaseKeys();
        Destination result = frame.setScreen(new ShopScreen(frame.getWidth(), frame.getHeight(), 60, controller) {
            private int step;

            @Override public void initialize() {
                super.initialize();
                inputDelay = Core.getCooldown(0);
            }

            @Override protected void update() {
                if (step >= keys.length) throw new AssertionError("Screen failed to return to menu");
                releaseKeys();
                if (keys[step] != 0) setKey(keys[step], true);
                super.update();
                if (captures[step] != null) capture(frame, captures[step]);
                step++;
            }
        });
        check(result == Destination.TITLE, "Frame.setScreen destination");
    }

    private static void capture(Frame frame, String name) {
        try {
            Field buffer = DrawManager.class.getDeclaredField("backBuffer");
            buffer.setAccessible(true);
            BufferedImage image = (BufferedImage) buffer.get(null);
            int width = Math.min(image.getWidth(), frame.getContentPane().getWidth());
            int height = Math.min(image.getHeight(), frame.getContentPane().getHeight());
            checkBackHintFits(image, width, height);
            ImageIO.write(image.getSubimage(0, 0, width, height), "png", output.resolve(name + ".png").toFile());
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        } catch (IOException exception) {
            throw new AssertionError(exception);
        }
    }

    private static void checkBackHintFits(BufferedImage image, int visibleWidth, int visibleHeight) {
        boolean found = false;
        int textColor = GameColors.TEXT.getRGB();
        for (int y = visibleHeight - 24; y < image.getHeight(); y++) {
            for (int x = visibleWidth * 2 / 3; x < image.getWidth(); x++) {
                if (image.getRGB(x, y) == textColor) {
                    check(x < visibleWidth && y < visibleHeight, "Esc Back is clipped by the window");
                    found = true;
                }
            }
        }
        check(found, "Esc Back is visible in the footer");
    }

    private static void releaseKeys() {
        for (int code = 0; code < 256; code++) setKey(code, false);
    }

    private static void setKey(int code, boolean down) {
        KeyEvent event = new KeyEvent(KEY_SOURCE, down ? KeyEvent.KEY_PRESSED : KeyEvent.KEY_RELEASED,
                0, 0, code, KeyEvent.CHAR_UNDEFINED);
        if (down) Core.getInputManager().keyPressed(event);
        else Core.getInputManager().keyReleased(event);
    }

    private static void check(boolean success, String message) {
        if (!success) throw new AssertionError(message);
    }
}
