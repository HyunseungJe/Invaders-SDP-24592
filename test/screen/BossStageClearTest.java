package screen;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Iterator;

import campaign.CampaignUpgrades;
import engine.Core;
import engine.GameColors;
import engine.GameSettings;
import engine.GameState;
import entity.Boss;
import entity.EnemyShip;
import entity.EnemyShipFormation;
import entity.Entity;
import entity.ShipType;
import records.RunSession;

/**
 * Standalone checks for the first completion condition of R4: a boss stage
 * cannot be cleared while its boss is alive.
 *
 * The formation is emptied on purpose, so the only thing left holding the
 * stage open is the boss. Without these checks a boss stage would clear the
 * moment the last ordinary enemy died, and the boss battle could be walked
 * past.
 */
public final class BossStageClearTest {

    private BossStageClearTest() {
    }

    private static void check(final boolean condition, final String message) {
        if (!condition)
            throw new AssertionError(message);
    }

    public static void main(final String[] args) throws Exception {
        for (int level : GameScreen.BOSS_LEVELS)
            checkABossStageWaitsForItsBoss(level);
        checkStageEightBoss();
        checkBossHealthBar();
        checkAnOrdinaryStageIsNotHeldOpen();

        System.out.println("Boss stage clear checks passed.");
    }

    /**
     * Plays a boss stage down to its last enemy and then follows the stage
     * through the three states the boss can leave it in: alive, exploding
     * and gone.
     *
     * @param level
     *            Boss stage to play.
     */
    private static void checkABossStageWaitsForItsBoss(final int level)
            throws Exception {
        String stage = "Stage " + level + ": ";
        GameScreen game = newGame(level);
        emptyTheFormation(game);
        checkBossBlocksClearance(game, stage);
    }

    private static void checkStageEightBoss() throws Exception {
        GameScreen game = newStageEight();
        game.initialize();
        setTime(read(game, "inputDelay"), 0L);
        Boss boss = bossOf(game);
        check(boss != null && boss.getType() == Boss.BossType.STAGE_EIGHT,
                "Stage 8 spawns the final boss");
        check(boss.getWidth() == 416 && boss.getHeight() == 120
                        && boss.getPositionX() == 16 && boss.getPositionY() == 56,
                "The large boss is centered near the top using its actual dimensions");
        check(boss.getMaxHealth() == 3200, "Stage 8 starts with the increased health");
        Method collision = GameScreen.class.getDeclaredMethod("checkCollision",
                Entity.class, Entity.class);
        collision.setAccessible(true);
        int wingX = boss.getPositionX() + boss.getWidth() - 2;
        int wingY = boss.getPositionY() + boss.getHeight() / 2;
        Entity shotAtWing = new Entity(wingX, wingY, 2, 2, Color.WHITE);
        check((Boolean) collision.invoke(game, shotAtWing, boss),
                "The extended body is included in the hitbox");
        for (int phase = 1; phase <= 3; phase++) {
            for (int frame = 0; frame < 20; frame++)
                boss.update(1, 447);
            check(boss.getPhase() == phase && boss.getPositionX() == 16 && boss.getPositionY() == 56,
                    "Stage 8 holds its spawn position in phase " + phase);
            if (phase < 3)
                damageBoss(game, 1050);
        }
        checkBossBlocksClearance(game, "Stage 8: ");
    }

    private static void checkBossHealthBar() throws Exception {
        GameScreen game = newStageEight();
        game.initialize();
        int maxHealth = bossOf(game).getMaxHealth();

        game.update();
        int fullWidth = healthFillWidth(36);
        check(fullWidth == game.getWidth() && healthFillWidth(37) == fullWidth,
                "The boss health bar spans the screen at full health");
        check(healthFillWidth(35) == 0 && healthFillWidth(38) == 0,
                "The boss health bar is two pixels high");

        damageBoss(game, maxHealth / 2);
        game.update();
        int halfWidth = healthFillWidth(36);
        BufferedImage image = (BufferedImage) read(Core.getDrawManager(), "backBuffer");
        check(halfWidth == game.getWidth() / 2 && image.getRGB(0, 36) == GameColors.ENEMY_SPECIAL.getRGB()
                        && image.getRGB(halfWidth, 36) != GameColors.ENEMY_SPECIAL.getRGB(),
                "The boss health bar shrinks from the right as it takes damage");

        damageBoss(game, maxHealth);
        game.update();
        check(healthFillWidth(36) == 0, "The boss health bar disappears on defeat");
    }

    private static int healthFillWidth(final int y) throws Exception {
        BufferedImage image = (BufferedImage) read(Core.getDrawManager(), "backBuffer");
        int width = 0;
        for (int x = 0; x < image.getWidth(); x++) {
            if (image.getRGB(x, y) == GameColors.ENEMY_SPECIAL.getRGB())
                width++;
        }
        return width;
    }

    private static GameScreen newStageEight() {
        return GameScreen.forStageEightBoss(new GameState(GameScreen.STAGE_EIGHT, 0, 2, 0, 0),
                448, 520, 60, ShipType.STANDARD, new RunSession("stage-eight"), CampaignUpgrades.none());
    }

    private static void checkBossBlocksClearance(final GameScreen game, final String stage)
            throws Exception {
        check(formationOf(game).isEmpty(), stage + "no ordinary enemies remain");

        // 1. The boss is still alive, so the stage may not end.
        check(!isBossCleared(game),
                stage + "a living boss holds the stage open");
        game.update();
        check(!levelFinished(game),
                stage + "the stage does not clear while the boss is alive");

        // Several frames in a row, in case only the first one is guarded.
        for (int frame = 0; frame < 5; frame++)
            game.update();
        check(!levelFinished(game),
                stage + "the stage stays open frame after frame");

        // 2. The boss has just died and its explosion is still on screen.
        Boss boss = bossOf(game);
        check(boss != null, stage + "a boss was spawned");
        damageBoss(game, boss.getMaxHealth());
        check(boss.isDefeated(), stage + "the boss was defeated");
        check(!isBossCleared(game),
                stage + "the explosion still holds the stage open");
        game.update();
        check(!levelFinished(game),
                stage + "the stage does not clear during the explosion");

        // 3. The explosion has been shown, so nothing is left on the stage.
        finishExplosion(game);
        check(isBossCleared(game),
                stage + "the stage is clear once the boss has gone");
        game.update();
        check(levelFinished(game),
                stage + "the stage ends once the boss has gone");
        check(game.isStageCleared(),
                stage + "the stage counts as cleared, not failed");
    }

    /**
     * A stage without a boss must not be held open by the boss check, or no
     * ordinary stage could ever be finished.
     */
    private static void checkAnOrdinaryStageIsNotHeldOpen() throws Exception {
        int level = ordinaryLevel();
        GameScreen game = newGame(level);

        check(isBossCleared(game),
                "Stage " + level + " has no boss holding it open");
        emptyTheFormation(game);
        game.update();
        check(levelFinished(game) && game.isStageCleared(),
                "Stage " + level + " clears when its enemies are gone");
        check(healthFillWidth(36) == 0, "An ordinary stage does not show a boss health bar");
    }

    /** @return A stage number that is not a boss stage. */
    private static int ordinaryLevel() {
        for (int level = 1;; level++) {
            boolean isBossLevel = false;
            for (int bossLevel : GameScreen.BOSS_LEVELS)
                if (bossLevel == level)
                    isBossLevel = true;
            if (!isBossLevel)
                return level;
        }
    }

    /**
     * Builds a one-enemy stage, with the opening countdown already over so
     * that a single update is a normal frame of play.
     *
     * @param level
     *            Stage number.
     * @return Screen ready to be updated.
     */
    private static GameScreen newGame(final int level) throws Exception {
        GameScreen game = GameScreenFixtures.gameScreen(new GameState(level, 0, 3, 0, 0),
                new GameSettings(1, 1, 60, 2000), false, 448, 520, 60);
        game.initialize();
        // Without this the screen is still counting down and skips its
        // gameplay, including the check being tested here.
        setTime(read(game, "inputDelay"), 0L);
        return game;
    }

    /** Destroys every enemy, the way a player clearing the stage would. */
    private static void emptyTheFormation(final GameScreen game)
            throws Exception {
        EnemyShipFormation formation = formationOf(game);
        Iterator<EnemyShip> enemies = formation.iterator();
        while (enemies.hasNext()) {
            EnemyShip enemy = enemies.next();
            if (!enemy.isDestroyed())
                formation.destroy(enemy);
        }
    }

    /** Marks the explosion as fully shown, instead of waiting for it. */
    private static void finishExplosion(final GameScreen game)
            throws Exception {
        setTime(read(game, "bossExplosionCooldown"), 0L);
    }

    private static void damageBoss(final GameScreen game, final int damage)
            throws Exception {
        Method damageBoss = GameScreen.class.getDeclaredMethod("damageBoss",
                int.class);
        damageBoss.setAccessible(true);
        damageBoss.invoke(game, damage);
    }

    private static boolean isBossCleared(final GameScreen game)
            throws Exception {
        Method isBossCleared = GameScreen.class
                .getDeclaredMethod("isBossCleared");
        isBossCleared.setAccessible(true);
        return ((Boolean) isBossCleared.invoke(game)).booleanValue();
    }

    private static Boss bossOf(final GameScreen game) throws Exception {
        Method getBossOnScreen = GameScreen.class
                .getDeclaredMethod("getBossOnScreen");
        getBossOnScreen.setAccessible(true);
        return (Boss) getBossOnScreen.invoke(game);
    }

    private static EnemyShipFormation formationOf(final GameScreen game)
            throws Exception {
        return (EnemyShipFormation) read(game, "enemyShipFormation");
    }

    private static boolean levelFinished(final GameScreen game)
            throws Exception {
        return ((Boolean) read(game, "levelFinished")).booleanValue();
    }

    /** Puts a cooldown back to its unstarted state, so it reads as over. */
    private static void setTime(final Object cooldown, final long value)
            throws Exception {
        field(cooldown.getClass(), "time").setLong(cooldown, value);
    }

    private static Object read(final Object target, final String name)
            throws Exception {
        return field(target.getClass(), name).get(target);
    }

    private static Field field(final Class<?> owner, final String name)
            throws Exception {
        Class<?> type = owner;
        while (type != null) {
            try {
                Field result = type.getDeclaredField(name);
                result.setAccessible(true);
                return result;
            } catch (NoSuchFieldException exception) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name + " on " + owner.getName());
    }
}
