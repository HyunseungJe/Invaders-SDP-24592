package engine;

import item.ItemSlots;

/**
 * Implements an object that stores the state of the game between levels.
 *
 * @author <a href="mailto:RobertoIA1987@gmail.com">Roberto Izquierdo Amo</a>
 *
 */
public class GameState {

    /** Current game level. */
    private int level;
    /** Current score. */
    private int score;
    /** Lives currently remaining. */
    private int livesRemaining;
    /** Bullets shot until now. */
    private int bulletsShot;
    /** Ships destroyed until now. */
    private int shipsDestroyed;
    /** Slots shared by the levels in this run. */
    private final ItemSlots itemSlots;

    /**
     * Constructor.
     *
     * @param level
     *            Current game level.
     * @param score
     *            Current score.
     * @param livesRemaining
     *            Lives currently remaining.
     * @param bulletsShot
     *            Bullets shot until now.
     * @param shipsDestroyed
     *            Ships destroyed until now.
     */
    public GameState(final int level, final int score,
            final int livesRemaining, final int bulletsShot,
            final int shipsDestroyed) {
        this(level, score, livesRemaining, bulletsShot, shipsDestroyed,
                new ItemSlots());
    }

    public GameState(final int level, final int score,
            final int livesRemaining, final int bulletsShot,
            final int shipsDestroyed, final ItemSlots itemSlots) {
        this.level = level;
        this.score = score;
        this.livesRemaining = livesRemaining;
        this.bulletsShot = bulletsShot;
        this.shipsDestroyed = shipsDestroyed;
        this.itemSlots = itemSlots;
    }

    /** Carries the run's current state into the next level. */
    public final GameState nextLevel() {
        return new GameState(this.level + 1, this.score, this.livesRemaining,
                this.bulletsShot, this.shipsDestroyed, this.itemSlots);
    }

    public final ItemSlots getItemSlots() {
        return this.itemSlots;
    }

    /**
     * @return the level
     */
    public final int getLevel() {
        return level;
    }

    /**
     * @return the score
     */
    public final int getScore() {
        return score;
    }

    /**
     * @return the livesRemaining
     */
    public final int getLivesRemaining() {
        return livesRemaining;
    }

    /**
     * @return the bulletsShot
     */
    public final int getBulletsShot() {
        return bulletsShot;
    }

    /**
     * @return the shipsDestroyed
     */
    public final int getShipsDestroyed() {
        return shipsDestroyed;
    }

}
