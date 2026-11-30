package entity;

import java.lang.reflect.Field;
import java.util.Iterator;

import engine.GameSettings;
import engine.GameState;
import screen.GameScreen;
import screen.GameScreenFixtures;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import campaign.CampaignStageData;

/**
 * Standalone checks that the formation's pace follows the stage setting and
 * the number of enemies left, and that it still starts at the pace the game
 * has today. The diagonal pattern used a fixed delay and a fixed step, so it
 * answered to neither.
 *
 * <p>The checks are on measured pixels per frame rather than on the ordering
 * alone: an earlier version of this harness compared two cases and passed
 * even with the whole diagonal branch deleted, because any delay derived
 * from movementSpeed satisfied it.</p>
 */
public final class FormationMovementSpeedTest {

    /** Pace of a full formation on the opening stage, in pixels per frame. */
    private static final double REFERENCE_PACE = 2.122;
    /** How far a measurement may drift before it counts as a change. */
    private static final double TOLERANCE = 0.05;
    /** Frames to average a measurement over. */
    private static final int SAMPLE_FRAMES = 600;
    /** MAX_STEP / STEP_INTERVAL, the fastest the pattern goes. */
    private static final double MAXIMUM_PACE = 16.0 / 2.0;

    private FormationMovementSpeedTest() {
    }

    private static void check(final boolean condition, final String message) {
        if (!condition)
            throw new AssertionError(message);
    }

    public static void main(final String[] args) throws Exception {
        checkOpeningStageKeepsThePaceItHasToday();
        checkCampaignStagesPreserveStartingPace();
        checkStageSettingChangesThePace();
        checkFormationSpeedsUpAsEnemiesAreDefeated();
        checkAdjacentCountsNearEndAreSmoothOnStageTwo();
        checkFastStageAcceleratesBeyondEarlyKills();
        checkPaceIsCapped();

        System.out.println("Formation movement speed checks passed.");
    }

    /**
     * The anchor. Making the pattern obey the settings must not change how
     * the first stage already plays, so this pins the measured pace rather
     * than only its direction.
     */
    private static void checkOpeningStageKeepsThePaceItHasToday()
            throws Exception {
        double pace = pace(60, 0);
        check(Math.abs(pace - REFERENCE_PACE) < TOLERANCE,
                "A full formation on the opening stage keeps its pace of "
                        + REFERENCE_PACE + " px/frame (measured " + pace + ")");
    }

    /** A stage configured to move slowly must actually move slowly. */
    private static void checkStageSettingChangesThePace() throws Exception {
        double slowest = pace(140, 0);
        double slow = pace(90, 0);
        double reference = pace(60, 0);
        double fast = pace(20, 0);

        check(slowest < slow && slow < reference && reference < fast,
                "The pace rises as the base speed setting falls (" + slowest
                        + " < " + slow + " < " + reference + " < " + fast
                        + ")");
        check(slowest < reference / 2,
                "A much slower stage is markedly slower, not a rounding "
                        + "difference (" + slowest + " vs " + reference + ")");
    }

    /** The formation accelerates gradually as it is thinned out. */
    private static void checkFormationSpeedsUpAsEnemiesAreDefeated()
        throws Exception {
        double full = pace(60, 0);
        double half = pace(60, 50);
        double nearlyCleared = pace(60, 90);
        double lastEnemy = pace(60, 95);

        check(full < half && half < nearlyCleared,
            "The pace rises as enemies are defeated (" + full + " < "
                + half + " < " + nearlyCleared + ")");
        check(nearlyCleared > full * 1.5 && nearlyCleared < full * 2.5,
            "A nearly cleared formation speeds up gradually rather than "
                + "spiking (" + full + " to " + nearlyCleared + ")");
        check(lastEnemy < full * 2.5,
            "The last remaining enemy stays within the gradual speed-up "
                + "range (" + full + " to " + lastEnemy + ")");
    }

    /** A nearly cleared formation must not jump across the screen. */
    private static void checkPaceIsCapped() throws Exception {
        double fastest = pace(20, 90);
        check(fastest <= MAXIMUM_PACE,
                "The pace stays within its cap of " + MAXIMUM_PACE
                        + " px/frame (measured " + fastest + ")");
    }

    /**
     * Measures how far the formation travels per frame, averaged over a
     * sample long enough to cover several steps.
     *
     * @param baseSpeed
     *            Base speed the stage is configured with.
     * @param killedPercent
     *            Share of the formation destroyed before measuring.
     * @return Pixels travelled per frame.
     */
    private static double pace(final int baseSpeed, final int killedPercent)
            throws Exception {
        EnemyShipFormation formation = formation(baseSpeed);
        destroyShare(formation, killedPercent);

        int lastX = readInt(formation, "positionX");
        int lastY = readInt(formation, "positionY");
        double travelled = 0;

        for (int frame = 0; frame < SAMPLE_FRAMES; frame++) {
            formation.update();
            int x = readInt(formation, "positionX");
            int y = readInt(formation, "positionY");
            travelled += Math.hypot(x - lastX, y - lastY);
            lastX = x;
            lastY = y;
        }
        return travelled / SAMPLE_FRAMES;
    }

    private static void destroyShare(final EnemyShipFormation formation,
            final int killedPercent) {
        if (killedPercent <= 0)
            return;

        int total = 0;
        for (Iterator<EnemyShip> it = formation.iterator(); it.hasNext();) {
            it.next();
            total++;
        }

        int toKill = total * killedPercent / 100;
        int killed = 0;
        for (Iterator<EnemyShip> it = formation.iterator();
                it.hasNext() && killed < toKill; killed++)
            formation.destroy(it.next());
    }


    /**
     * Builds a formation attached to a real screen. GameScreen owns that
     * wiring, so it is borrowed rather than rebuilt here.
     */

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static EnemyShipFormation formation(final int baseSpeed)
            throws Exception {

        GameScreen game = GameScreenFixtures.gameScreen(
                new GameState(1, 0, 3, 0, 0),
                new GameSettings(5, 4, baseSpeed, 2000),
                false, 448, 520, 60);

        game.initialize();

        Field field = GameScreen.class.getDeclaredField("enemyShipFormation");
        field.setAccessible(true);

        EnemyShipFormation formation =
                (EnemyShipFormation) field.get(game);

        // Explicitly select the diagonal pattern.
        Field patternField = EnemyShipFormation.class
                .getDeclaredField("movementPattern");

        patternField.setAccessible(true);
        patternField.set(formation,
                Enum.valueOf((Class<Enum>) patternField.getType(),
                        "DIAGONAL_BOUNCE"));

        return formation;
    }

    private static int readInt(final Object target, final String name)
            throws Exception {
        Field field = EnemyShipFormation.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.getInt(target);
    }

    /**
     * On normal stage 2 (wave pattern, 25 enemies), defeating one enemy near
     * the end must change the actual pace smoothly rather than jumping by 25%.
     */
    private static void checkAdjacentCountsNearEndAreSmoothOnStageTwo()
        throws Exception {
        GameSettings stage2 = CampaignStageData.getStageSettings(2);
        double fourLeft = stagePace(stage2, 2, 21);
        double threeLeft = stagePace(stage2, 2, 22);
        double twoLeft = stagePace(stage2, 2, 23);
        double oneLeft = stagePace(stage2, 2, 24);

        check(fourLeft < threeLeft && threeLeft < twoLeft
                && twoLeft < oneLeft,
            "Stage 2 pace increases across adjacent end-game counts ("
                + fourLeft + " < " + threeLeft + " < " + twoLeft
                + " < " + oneLeft + ")");
        check((threeLeft - fourLeft) / fourLeft < 0.08,
            "Stage 2 pace change from 4 to 3 enemies stays gradual ("
                + fourLeft + " to " + threeLeft + ")");
        check((twoLeft - threeLeft) / threeLeft < 0.08,
            "Stage 2 pace change from 3 to 2 enemies stays gradual ("
                + threeLeft + " to " + twoLeft + ")");
        check((oneLeft - twoLeft) / twoLeft < 0.08,
            "Stage 2 pace change from 2 to 1 enemy stays gradual ("
                + twoLeft + " to " + oneLeft + ")");
    }

    /**
     * On normal stage 7 (56 enemies, baseSpeed 2), the formation must keep
     * accelerating well past the first 7 kills instead of clamping early.
     */
    private static void checkFastStageAcceleratesBeyondEarlyKills()
        throws Exception {
        GameSettings stage7 = CampaignStageData.getStageSettings(7);
        double full = stagePace(stage7, 7, 0);
        double afterSeven = stagePace(stage7, 7, 7);
        double half = stagePace(stage7, 7, 28);
        double threeQuarters = stagePace(stage7, 7, 42);
        double lastEnemy = stagePace(stage7, 7, 55);

        check(full < afterSeven && afterSeven < half && half < threeQuarters
                && threeQuarters < lastEnemy,
            "Stage 7 keeps accelerating across the full wave (" + full
                + " < " + afterSeven + " < " + half + " < "
                + threeQuarters + " < " + lastEnemy + ")");
        check(lastEnemy > afterSeven * 1.15,
            "Stage 7 still gains meaningful pace over the remaining 49 "
                + "enemies (" + afterSeven + " to " + lastEnemy + ")");
        check(lastEnemy <= MAXIMUM_PACE,
            "Stage 7 stays within the pace cap of " + MAXIMUM_PACE
                + " px/frame (measured " + lastEnemy + ")");
    }

    /**
     * Measures a campaign stage's actual ship pace after defeating an exact
     * number of enemies in deterministic top-left order.
     */
    private static double stagePace(final GameSettings settings,
                                    final int level, final int toKill) throws Exception {
        GameScreen game = GameScreenFixtures.gameScreen(
            new GameState(level, 0, 3, 0, 0),
            settings, false, 448, 520, 60);
        game.initialize();

        Field field = GameScreen.class.getDeclaredField("enemyShipFormation");
        field.setAccessible(true);
        EnemyShipFormation formation = (EnemyShipFormation) field.get(game);

        destroyExactCount(formation, toKill);
        formation.update();

        EnemyShip tracked = null;
        for (EnemyShip ship : formation) {
            if (!ship.isDestroyed()) {
                tracked = ship;
                break;
            }
        }
        check(tracked != null, "Expected a surviving ship to track");

        int lastX = tracked.getPositionX();
        int lastY = tracked.getPositionY();
        double travelled = 0;
        int frames = SAMPLE_FRAMES * 2;

        for (int frame = 0; frame < frames; frame++) {
            formation.update();
            int x = tracked.getPositionX();
            int y = tracked.getPositionY();
            travelled += Math.hypot(x - lastX, y - lastY);
            lastX = x;
            lastY = y;
        }
        return travelled / frames;
    }

    private static void destroyExactCount(final EnemyShipFormation formation,
                                          final int toKill) {
        if (toKill <= 0)
            return;
        List<EnemyShip> ships = new ArrayList<EnemyShip>();
        for (EnemyShip ship : formation)
            ships.add(ship);
        Collections.sort(ships, new Comparator<EnemyShip>() {
            public int compare(final EnemyShip left, final EnemyShip right) {
                if (left.getPositionX() != right.getPositionX())
                    return left.getPositionX() - right.getPositionX();
                return left.getPositionY() - right.getPositionY();
            }
        });
        for (int i = 0; i < toKill && i < ships.size(); i++)
            formation.destroy(ships.get(i));
    }

    /**
     * Full formations on every campaign stage must keep their original integer
     * starting step (for example, 2 px on stage 2 instead of drifting to
     * 2.33 px).
     */
    private static void checkCampaignStagesPreserveStartingPace()
        throws Exception {
        int[] expectedSteps = { 2, 2, 5, 3, 4, 14, 11 };
        int totalStages = CampaignStageData.getTotalStages();
        check(totalStages == expectedSteps.length,
            "Expected " + expectedSteps.length + " campaign stages (got "
                + totalStages + ")");

        for (int level = 1; level <= totalStages; level++) {
            GameSettings settings = CampaignStageData.getStageSettings(level);
            int expectedStep = expectedSteps[level - 1];
            boolean diagonal = (level - 1) % 3 == 2;

            GameScreen game = GameScreenFixtures.gameScreen(
                new GameState(level, 0, 3, 0, 0),
                settings, false, 448, 520, 60);
            game.initialize();

            Field field = GameScreen.class
                .getDeclaredField("enemyShipFormation");
            field.setAccessible(true);
            EnemyShipFormation formation =
                (EnemyShipFormation) field.get(game);

            EnemyShip tracked = null;
            for (EnemyShip ship : formation) {
                if (!ship.isDestroyed()) {
                    tracked = ship;
                    break;
                }
            }
            check(tracked != null, "Stage " + level + " has a ship to track");

            int lastX = tracked.getPositionX();
            int lastY = tracked.getPositionY();
            int movesObserved = 0;
            int maxHorizontalStep = 0;
            double maxEuclideanStep = 0;

            for (int frame = 0; frame < SAMPLE_FRAMES; frame++) {
                formation.update();
                int x = tracked.getPositionX();
                int y = tracked.getPositionY();
                int dx = Math.abs(x - lastX);
                int dy = Math.abs(y - lastY);

                if (dx > 0 || dy > 0) {
                    movesObserved++;
                    maxHorizontalStep = Math.max(maxHorizontalStep, dx);
                    double dist = Math.hypot(dx, dy);
                    maxEuclideanStep = Math.max(maxEuclideanStep, dist);

                    if (!diagonal && movesObserved <= 8) {
                        check(dx == expectedStep, "Stage " + level
                            + " full formation keeps its " + expectedStep
                            + " px horizontal step (move " + movesObserved
                            + " moved " + dx + " px)");
                    } else if (diagonal && movesObserved <= 3) {
                        check(Math.abs(dist - expectedStep) <= 0.75, "Stage "
                            + level + " diagonal starting step stays at "
                            + expectedStep + " px (move " + movesObserved
                            + " moved " + dist + " px)");
                    }
                }
                lastX = x;
                lastY = y;
            }

            check(movesObserved >= 8,
                "Stage " + level + " produced movement steps");
            check(readInt(formation, "movementSpeed")
                    == settings.getBaseSpeed() + 10,
                "Stage " + level + " full formation keeps initial "
                    + "movementSpeed");
            check(readDouble(formation, "stepRemainder") == 0.0,
                "Stage " + level + " full formation accumulates no "
                    + "fractional remainder");
            if (diagonal) {
                check(maxEuclideanStep <= expectedStep + 0.75, "Stage "
                    + level + " never exceeds its " + expectedStep
                    + " px starting diagonal step (max "
                    + maxEuclideanStep + ")");
            } else {
                check(maxHorizontalStep == expectedStep, "Stage " + level
                    + " max horizontal step stays at " + expectedStep
                    + " px (measured " + maxHorizontalStep + ")");
            }
        }
    }

    private static double readDouble(final Object target, final String name)
        throws Exception {
        Field field = EnemyShipFormation.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.getDouble(target);
    }
}
