package engine;

import entity.item.AnnihilatorItem;
import entity.item.ChameleonHull;
import entity.item.ClusterGrenadeItem;
import entity.item.Hyperfire;
import entity.item.Item;
import entity.item.ShieldItem;
import entity.item.TwinCanon;
import item.ItemSlots;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import screen.Screen;

import static org.junit.jupiter.api.Assertions.*;

class ItemSpriteRenderingTest {
    private static final int SCREEN_WIDTH = 448;
    private static final int SCREEN_HEIGHT = 520;
    private static final Color BACKGROUND = new Color(8, 10, 26);
    private final DrawManager drawManager = Core.getDrawManager();

    @Test
    void everyItemHasItsOwnSpriteAndRetainsItsOriginalDimensions()
            throws Exception {
        Item[] items = items();
        DrawManager.SpriteType[] expectedTypes = {
                DrawManager.SpriteType.EnergyShield,
                DrawManager.SpriteType.TwinCannon,
                DrawManager.SpriteType.OrbitalAnnihilator,
                DrawManager.SpriteType.Hyperfire,
                DrawManager.SpriteType.ChameleonHull,
                DrawManager.SpriteType.ClusterGrenade
        };
        int[][] expectedItemSizes = {
                { 13, 8 },
                { 26, 16 },
                { 14, 28 },
                { 16, 24 },
                { 26, 26 },
                { 22, 28 }
        };
        int[][] expectedSpriteSizes = {
                { 13, 8 },
                { 13, 8 },
                { 7, 14 },
                { 8, 12 },
                { 13, 13 },
                { 11, 14 }
        };
        Map<DrawManager.SpriteType, boolean[][]> sprites = spriteMap();
        Set<DrawManager.SpriteType> itemTypes = new HashSet<DrawManager.SpriteType>();

        for (int i = 0; i < items.length; i++) {
            assertEquals(expectedTypes[i], items[i].getSpriteType());
            assertTrue(itemTypes.add(items[i].getSpriteType()));
            assertEquals(expectedItemSizes[i][0], items[i].getWidth());
            assertEquals(expectedItemSizes[i][1], items[i].getHeight());
            boolean[][] sprite = sprites.get(items[i].getSpriteType());
            assertNotNull(sprite);
            assertEquals(expectedSpriteSizes[i][0], sprite.length);
            assertEquals(expectedSpriteSizes[i][1], sprite[0].length);
            for (int j = 0; j < i; j++) {
                assertFalse(Arrays.deepEquals(sprite,
                        sprites.get(items[j].getSpriteType())));
            }
        }

        DrawManager.SpriteType[] nonItemTypes = {
                DrawManager.SpriteType.Ship,
                DrawManager.SpriteType.ShipDestroyed,
                DrawManager.SpriteType.EnemyShipA1,
                DrawManager.SpriteType.EnemyShipA2,
                DrawManager.SpriteType.EnemyShipB1,
                DrawManager.SpriteType.EnemyShipB2,
                DrawManager.SpriteType.EnemyShipC1,
                DrawManager.SpriteType.EnemyShipC2,
                DrawManager.SpriteType.EnemyShipSpecial,
                DrawManager.SpriteType.Explosion,
                DrawManager.SpriteType.FallingObstacle
        };
        for (Item item : items) {
            for (DrawManager.SpriteType nonItemType : nonItemTypes) {
                assertFalse(Arrays.deepEquals(
                        sprites.get(item.getSpriteType()),
                        sprites.get(nonItemType)));
            }
        }
    }

    @Test
    void fallingItemsAndOccupiedSlotsRenderTheirRegisteredSprites()
            throws Exception {
        Screen screen = new Screen(SCREEN_WIDTH, SCREEN_HEIGHT, 60);
        drawManager.initDrawing(screen);
        try {
            Graphics graphics = drawManager.getBackBufferGraphics();
            graphics.setColor(BACKGROUND);
            graphics.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);

            Item[] items = items();
            int[] itemX = { 52, 194, 336, 52, 194, 336 };
            int[] itemY = { 184, 184, 184, 314, 314, 314 };
            for (int i = 0; i < items.length; i++) {
                drawManager.drawEntity(items[i], itemX[i], itemY[i]);
            }

            ItemSlots slots = new ItemSlots();
            assertTrue(slots.onItemPickedUp(items[0]));
            assertTrue(slots.onItemPickedUp(items[1]));
            drawManager.drawItemSlots(slots);
            assertFallingSprite(items[0], itemX[0], itemY[0]);
            assertFallingSprite(items[1], itemX[1], itemY[1]);
            assertFallingSprite(items[2], itemX[2], itemY[2]);
            assertFallingSprite(items[3], itemX[3], itemY[3]);
            assertFallingSprite(items[4], itemX[4], itemY[4]);
            assertFallingSprite(items[5], itemX[5], itemY[5]);
            assertSlotSprite(items[0], 39, 56);
            assertSlotSprite(items[1], 39, 76);
            assertTrue(hasColor(10, 58, 20, 72, Color.ORANGE),
                    "The selected slot marker should remain visible");

            graphics.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
            graphics.setColor(Color.WHITE);
            graphics.drawString("ITEMS FALLING", 175, 150);
            graphics.drawString("Energy Shield", 22, 234);
            graphics.drawString("Twin Cannon", 164, 234);
            graphics.drawString("Orbital Annihilator", 304, 234);
            graphics.drawString("Hyperfire", 22, 364);
            graphics.drawString("Chameleon Hull", 164, 364);
            graphics.drawString("Cluster Grenade", 304, 364);
            File output = new File("out/item-sprites-and-slots.png");
            assertTrue(output.getParentFile().isDirectory());
            assertTrue(ImageIO.write(backBuffer(), "png", output));
        } finally {
            drawManager.completeDrawing(screen);
        }
    }

    @Test
    void emptySlotsDoNotDrawAnItemIcon() throws Exception {
        Screen screen = new Screen(SCREEN_WIDTH, SCREEN_HEIGHT, 60);
        drawManager.initDrawing(screen);
        try {
            Graphics graphics = drawManager.getBackBufferGraphics();
            graphics.setColor(BACKGROUND);
            graphics.fillRect(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
            drawManager.drawItemSlots(new ItemSlots());
            assertRegionHasColor(39, 56, 16, 14, BACKGROUND);
            assertRegionHasColor(39, 76, 16, 14, BACKGROUND);
        } finally {
            drawManager.completeDrawing(screen);
        }
    }

    private Item[] items() {
        return new Item[] {
                new ShieldItem(0, 0),
                new TwinCanon(0, 0),
                new AnnihilatorItem(0, 0),
                new Hyperfire(0, 0),
                new ChameleonHull(0, 0),
                new ClusterGrenadeItem(0, 0)
        };
    }

    @SuppressWarnings("unchecked")
    private Map<DrawManager.SpriteType, boolean[][]> spriteMap()
            throws Exception {
        Field field = DrawManager.class.getDeclaredField("spriteMap");
        field.setAccessible(true);
        return (Map<DrawManager.SpriteType, boolean[][]>) field.get(null);
    }

    private BufferedImage backBuffer() throws Exception {
        Field field = DrawManager.class.getDeclaredField("backBuffer");
        field.setAccessible(true);
        return (BufferedImage) field.get(null);
    }

    private void assertFallingSprite(final Item item, final int positionX,
            final int positionY) throws Exception {
        boolean[][] sprite = spriteMap().get(item.getSpriteType());
        BufferedImage image = backBuffer();
        for (int x = 0; x < sprite.length; x++) {
            for (int y = 0; y < sprite[x].length; y++) {
                int expected = (sprite[x][y] ? item.getColor() : BACKGROUND)
                        .getRGB();
                for (int pixelX = 0; pixelX < 2; pixelX++) {
                    for (int pixelY = 0; pixelY < 2; pixelY++) {
                        assertEquals(expected, image.getRGB(positionX + x * 2
                                + pixelX, positionY + y * 2 + pixelY));
                    }
                }
            }
        }
    }

    private void assertSlotSprite(final Item item, final int positionX,
            final int positionY) throws Exception {
        boolean[][] sprite = spriteMap().get(item.getSpriteType());
        BufferedImage image = backBuffer();
        for (int x = 0; x < sprite.length; x++) {
            for (int y = 0; y < sprite[x].length; y++) {
                int expected = (sprite[x][y] ? item.getColor() : BACKGROUND)
                        .getRGB();
                assertEquals(expected, image.getRGB(positionX + x,
                        positionY + y));
            }
        }
    }

    private boolean hasColor(final int x, final int y, final int width,
            final int height, final Color color) throws Exception {
        BufferedImage image = backBuffer();
        for (int pixelX = x; pixelX < x + width; pixelX++) {
            for (int pixelY = y; pixelY < y + height; pixelY++) {
                if (image.getRGB(pixelX, pixelY) == color.getRGB()) {
                    return true;
                }
            }
        }
        return false;
    }

    private void assertRegionHasColor(final int x, final int y,
            final int width, final int height, final Color color)
            throws Exception {
        BufferedImage image = backBuffer();
        for (int pixelX = x; pixelX < x + width; pixelX++) {
            for (int pixelY = y; pixelY < y + height; pixelY++) {
                assertEquals(color.getRGB(), image.getRGB(pixelX, pixelY));
            }
        }
    }
}
