package engine;

import static org.junit.jupiter.api.Assertions.*;

import boss.BossManager;
import currency.PlayerAssets;
import currency.PlayerAssetsState;
import entity.item.AnnihilatorItem;
import entity.item.ClusterGrenadeItem;
import entity.item.Hyperfire;
import entity.item.ItemEffectContext;
import entity.item.TwinCanon;
import event.DefeatedEnemyType;
import event.EnemyDefeatedEvent;
import item.BuffManager;
import item.ItemSlots;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.function.LongSupplier;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import records.Achievement;
import records.RecordsService;
import records.RunSession;
import screen.GameScreen;
import screen.GameScreenFixtures;
import screen.Screen;
import shop.ShopController;
import shop.ShopProducts;

class GameplayNoticeRenderingTest {
    private static final int WIDTH = 432;

    @TempDir Path temp;

    @ParameterizedTest
    @CsvSource({"1, 520", "5, 490"})
    void consecutiveNoticesLeaveTheHudClearWithItemsAndBuffs(int level, int height) throws Exception {
        RecordsService records = new RecordsService(temp.resolve("records.properties"));
        Field recordsField = field(Core.class, "recordsService");
        Field shopField = field(Core.class, "shopController");
        Field rewardsField = field(Core.class, "campaignRewards");
        Object previousRecords = recordsField.get(null);
        Object previousShop = shopField.get(null);
        Object previousRewards = rewardsField.get(null);
        try {
            PlayerAssets assets = new PlayerAssets();
            assertTrue(assets.restore(new PlayerAssetsState(240, null, null)));
            recordsField.set(null, records);
            shopField.set(null, new ShopController(assets, ShopProducts.availableProducts(), state -> { }));
            rewardsField.set(null, new CampaignRewards(assets, Core.getFileManager(), temp.resolve("assets.properties")));

            RunSession run = new RunSession("notice-layout");
            records.startRun(run.getRunId());
            ItemSlots slots = new ItemSlots();
            assertTrue(slots.onItemPickedUp(new AnnihilatorItem(0, 0)));
            assertTrue(slots.onItemPickedUp(new ClusterGrenadeItem(0, 0)));
            GameScreen game = GameScreenFixtures.gameScreen(new GameState(level, 1250, 3, 0, 0, slots),
                    new GameSettings(3, 7, 60, 2000), false, WIDTH, height, 60, run);
            game.initialize();
            BossManager bossManager = (BossManager) field(GameScreen.class, "bossManager").get(game);
            assertEquals(level == 5, bossManager.getBoss() != null);

            Constructor<BuffManager> constructor = BuffManager.class.getDeclaredConstructor(LongSupplier.class);
            constructor.setAccessible(true);
            BuffManager buffs = constructor.newInstance((LongSupplier) () -> 0L);
            ItemEffectContext effects = (ItemEffectContext) field(GameScreen.class, "itemEffectContext").get(game);
            assertTrue(buffs.activate(new Hyperfire(0, 0), effects));
            assertTrue(buffs.activate(new TwinCanon(0, 0), effects));
            field(GameScreen.class, "buffManager").set(game, buffs);

            Method draw = GameScreen.class.getDeclaredMethod("draw", boolean.class);
            draw.setAccessible(true);
            Method updateNotice = GameScreen.class.getDeclaredMethod("updateAchievementNotice");
            updateNotice.setAccessible(true);
            Field visible = field(GameScreen.class, "visibleAchievement");
            Field expires = field(GameScreen.class, "achievementNoticeUntil");
            BufferedImage baseline = render(game, draw);

            game.getGameplayEvents().publish(new EnemyDefeatedEvent(run.getRunId(), "first-enemy", DefeatedEnemyType.A));
            records.activeDuration(run.getRunId(), 60_000L);
            updateNotice.invoke(game);
            assertSame(Achievement.FIRST_ENEMY, visible.get(game));
            expires.setLong(game, Long.MAX_VALUE);
            updateNotice.invoke(game);
            assertSame(Achievement.FIRST_ENEMY, visible.get(game));
            BufferedImage first = render(game, draw);
            capture(first, "stage-" + level);

            expires.setLong(game, 0L);
            updateNotice.invoke(game);
            assertSame(Achievement.SIXTY_SECONDS, visible.get(game));
            BufferedImage next = render(game, draw);

            int hudHeight = 150;
            int[] hud = baseline.getRGB(0, 0, WIDTH, hudHeight, null, 0, WIDTH);
            assertArrayEquals(hud, first.getRGB(0, 0, WIDTH, hudHeight, null, 0, WIDTH));
            assertArrayEquals(hud, next.getRGB(0, 0, WIDTH, hudHeight, null, 0, WIDTH));
            assertFalse(Arrays.equals(pixels(baseline), pixels(first)));
            assertFalse(Arrays.equals(pixels(first), pixels(next)));
        } finally {
            recordsField.set(null, previousRecords);
            shopField.set(null, previousShop);
            rewardsField.set(null, previousRewards);
            records.close();
        }
    }

    @Test
    void longTextWrapsInsideTheWindowWithoutCoveringTheCountdown() throws Exception {
        Screen screen = new Screen(320, 460, 60);
        DrawManager drawManager = Core.getDrawManager();
        drawManager.initDrawing(screen);
        try {
            drawManager.drawCountDown(screen, 1, 3, false);
            BufferedImage frame = backBuffer();
            int[] before = pixels(frame);
            new GameplayHudRenderer(new DrawContext(drawManager)).drawNotice(screen,
                    "Achievement unlocked: Campaign Survivor Across the Entire Fleet",
                    "Survive every encounter, finish the entire campaign, and return to the hangar "
                            + "to equip the new appearance on any of your compatible ships. "
                            + "Progress is saved for the next session.".repeat(4));
            int[] after = pixels(frame);
            Rectangle changed = null;
            int firstDetailRow = screen.getHeight();
            int lastDetailRow = -1;
            for (int i = 0; i < after.length; i++) {
                if (after[i] == before[i])
                    continue;
                int x = i % screen.getWidth();
                int y = i / screen.getWidth();
                if (changed == null)
                    changed = new Rectangle(x, y, 1, 1);
                else
                    changed.add(x, y);
                if (after[i] == GameColors.TEXT.getRGB()) {
                    firstDetailRow = Math.min(firstDetailRow, y);
                    lastDetailRow = Math.max(lastDetailRow, y);
                }
            }
            assertNotNull(changed);
            assertTrue(changed.x > 0 && changed.getMaxX() < screen.getWidth());
            assertTrue(changed.y > screen.getHeight() / 2 + screen.getHeight() / 12);
            assertTrue(changed.getMaxY() < screen.getHeight());
            assertTrue(lastDetailRow - firstDetailRow >= drawManager.getRegularFontMetrics().getHeight(),
                    "The description should occupy multiple readable lines.");
            capture(frame, "wrapped-notice");
        } finally {
            drawManager.completeDrawing(screen);
        }
    }

    private static BufferedImage render(GameScreen screen, Method draw) throws Exception {
        draw.invoke(screen, true);
        return backBuffer();
    }

    private static BufferedImage backBuffer() throws Exception {
        return (BufferedImage) field(DrawManager.class, "backBuffer").get(null);
    }

    private static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private static void capture(BufferedImage image, String name) throws Exception {
        String directory = System.getenv("INVADERS_NOTICE_SCREENSHOTS");
        if (directory != null && !directory.isBlank()) {
            Path output = Files.createDirectories(Path.of(directory));
            ImageIO.write(image, "png", output.resolve(name + ".png").toFile());
        }
    }

    private static Field field(Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
