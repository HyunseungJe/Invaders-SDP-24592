package entity;

import java.util.ArrayList;
import java.util.List;

/**
 * Manages the player's discrete lives and damage processing. The current game
 * does not model a separate health pool; one accepted hit consumes one life.
 *
 * A timed slow can affect ship movement. Its timing and notifications are
 * held here so the Gameplay HUD can react without polling.
 *
 * Every change is announced to the registered
 * {@link PlayerStatusListener}s, so the Gameplay HUD and Visual Effect
 * System can react without polling.
 */
public class PlayerStatus {

    /** Duration of the slow debuff, in milliseconds. */
    private static final int SLOW_DURATION = 2000;

    /** Result of an attempt to apply the slow debuff. */
    public enum SlowApplicationResult {
        /** A new slow debuff was applied. */
        STARTED,
        /** The active slow debuff's duration was restarted. */
        REFRESHED,
        /** The player has no remaining lives. */
        PLAYER_DEAD
    }

    /** Current number of lives. */
    private int lives;
    /** Maximum number of lives for the selected game setup. */
    private final int maxLives;
    /** Point in time the current slow debuff expires. */
    private long slowExpiryTime;
    /** Ship whose movement is currently affected by the slow debuff. */
    private Ship slowedShip;
    /** Whether the ship's current speed was following its base speed. */
    private boolean slowFollowsBaseSpeed;
    /** Last base speed observed while the slow debuff was active. */
    private int slowTrackedBaseSpeed;
    /** Last current speed observed while the slow debuff was active. */
    private int slowTrackedCurrentSpeed;
    /** Last explicit base-stat restore observed for the slowed ship. */
    private long slowTrackedBaseStatsRestoreVersion;
    /** Listeners from the other systems. */
    private final List<PlayerStatusListener> listeners =
            new ArrayList<PlayerStatusListener>();

    /**
     * Creates a valid player-life state.
     *
     * @param initialLives
     *            Initial number of lives.
     * @param maxLives
     *            Maximum number of lives.
     */
    public PlayerStatus(final int initialLives, final int maxLives) {
        if (maxLives <= 0)
            throw new IllegalArgumentException(
                    "Maximum lives must be positive.");
        if (initialLives < 0 || initialLives > maxLives)
            throw new IllegalArgumentException(
                    "Initial lives must be between zero and the maximum.");

        this.lives = initialLives;
        this.maxLives = maxLives;
    }

    /**
     * Registers a listener. Registering the same listener twice has no
     * effect, so it never receives an event twice.
     *
     * @param listener
     *            Listener to add.
     */
    public final void addListener(final PlayerStatusListener listener) {
        if (listener != null && !this.listeners.contains(listener))
            this.listeners.add(listener);
    }

    /**
     * Removes a listener.
     *
     * @param listener
     *            Listener to remove.
     */
    public final void removeListener(final PlayerStatusListener listener) {
        this.listeners.remove(listener);
    }

    /**
     * Sends an event to all listeners.
     *
     * @param event
     *            Event to send.
     */
    private void publish(final PlayerStatusEvent event) {
        // Copy so that a listener may add or remove one during the call.
        for (PlayerStatusListener listener
                : new ArrayList<PlayerStatusListener>(this.listeners))
            listener.onPlayerStatusEvent(event);
    }

    /**
     * Updates timed player effects. {@link screen.GameScreen} calls this once
     * per frame so an expired slow is ended and announced.
     */
    public final void update() {
        updateSlowDebuff();
    }

    /**
     * Applies or refreshes a two-second, 50-percent movement slow. Successful
     * starts and refreshes are published to the registered status listeners.
     *
     * @param ship
     *            Player ship to affect.
     * @return Whether the effect started, refreshed, or the player was dead.
     * @throws IllegalArgumentException
     *             If {@code ship} is {@code null}.
     */
    public final SlowApplicationResult applySlow(final Ship ship) {
        if (ship == null)
            throw new IllegalArgumentException("Ship cannot be null.");

        updateSlowDebuff();
        if (!isAlive())
            return SlowApplicationResult.PLAYER_DEAD;

        boolean refreshed = isSlowActive() && this.slowedShip == ship;
        if (this.slowedShip != null && this.slowedShip != ship)
            endSlowDebuff();
        if (!refreshed) {
            this.slowedShip = ship;
            this.slowTrackedBaseSpeed = ship.getBaseSpeed();
            this.slowTrackedCurrentSpeed = ship.getSpeed();
            this.slowTrackedBaseStatsRestoreVersion =
                    ship.getBaseStatsRestoreVersion();
            this.slowFollowsBaseSpeed =
                    ship.getSpeed() == this.slowTrackedBaseSpeed;
            ship.setSlowDebuffActive(true);
        }
        this.slowExpiryTime = currentTimeMillis() + SLOW_DURATION;
        publish(refreshed ? PlayerStatusEvent.slowRefreshed(this)
                : PlayerStatusEvent.slowStarted(this));
        return refreshed ? SlowApplicationResult.REFRESHED
                : SlowApplicationResult.STARTED;
    }

    /** @return Whether the slow debuff is currently active. */
    public final boolean isSlowActive() {
        return isSlowActiveAt(currentTimeMillis());
    }

    /**
     * Reports how much slow duration is left.
     *
     * @return Milliseconds remaining, or zero when inactive.
     */
    public final int getSlowRemainingMillis() {
        return getSlowRemainingMillisAt(currentTimeMillis());
    }

    /** Checks the logical slow state without mutating it or publishing events. */
    final boolean isSlowActiveAt(final long now) {
        return this.slowedShip != null && isAlive()
                && now < this.slowExpiryTime;
    }

    /** Returns remaining slow time using the same instant as the state check. */
    final int getSlowRemainingMillisAt(final long now) {
        if (!isSlowActiveAt(now))
            return 0;
        return (int) (this.slowExpiryTime - now);
    }

    /** Ends the active movement-only slow, if one is present. */
    public final void clearSlowDebuff() {
        endSlowDebuff();
    }

    /** @return Full duration of the slow debuff, in milliseconds. */
    public static int getSlowDuration() {
        return SLOW_DURATION;
    }

    /** Synchronizes slow state with life, base speed, and expiry. */
    private void updateSlowDebuff() {
        if (this.slowedShip == null)
            return;

        if (!isAlive()) {
            endSlowDebuff();
            return;
        }

        if (this.slowedShip.getBaseStatsRestoreVersion()
                != this.slowTrackedBaseStatsRestoreVersion) {
            this.slowTrackedBaseStatsRestoreVersion =
                    this.slowedShip.getBaseStatsRestoreVersion();
            this.slowTrackedBaseSpeed = this.slowedShip.getBaseSpeed();
            this.slowTrackedCurrentSpeed = this.slowedShip.getSpeed();
            this.slowFollowsBaseSpeed = true;
            this.slowedShip.resetSlowMovementRemainders();
        } else if (this.slowFollowsBaseSpeed) {
            if (this.slowedShip.getSpeed()
                    != this.slowTrackedCurrentSpeed) {
                // A separate current-stat change takes precedence over the base.
                this.slowFollowsBaseSpeed = false;
                this.slowTrackedCurrentSpeed = this.slowedShip.getSpeed();
                this.slowedShip.resetSlowMovementRemainders();
            } else if (this.slowedShip.getBaseSpeed()
                    != this.slowTrackedBaseSpeed) {
                this.slowTrackedBaseSpeed = this.slowedShip.getBaseSpeed();
                this.slowedShip.setSpeed(this.slowTrackedBaseSpeed);
                this.slowTrackedCurrentSpeed = this.slowTrackedBaseSpeed;
                this.slowedShip.resetSlowMovementRemainders();
            }
        } else if (this.slowedShip.getSpeed()
                != this.slowTrackedCurrentSpeed) {
            this.slowTrackedCurrentSpeed = this.slowedShip.getSpeed();
            this.slowedShip.resetSlowMovementRemainders();
        }

        if (currentTimeMillis() >= this.slowExpiryTime)
            endSlowDebuff();
    }

    /** Ends the movement-only modifier without touching the firing interval. */
    private void endSlowDebuff() {
        boolean wasActive = this.slowedShip != null;
        if (wasActive) {
            if (this.slowFollowsBaseSpeed
                    && this.slowedShip.getSpeed() == this.slowTrackedBaseSpeed)
                this.slowedShip.setSpeed(this.slowedShip.getBaseSpeed());
            this.slowedShip.setSlowDebuffActive(false);
        }
        this.slowedShip = null;
        this.slowExpiryTime = 0;
        this.slowFollowsBaseSpeed = false;
        if (wasActive)
            publish(PlayerStatusEvent.slowEnded(this));
    }

    /**
     * Announces a hit that a protection outside this class absorbed, such as
     * the Energy Shield item held by {@link Ship}. No life is taken; this
     * only tells the listeners, so that a blocked hit is reported the same
     * way whichever external protection blocked it.
     *
     * @param damage
     *            Amount of damage that was absorbed.
     */
    public final void announceDamageBlocked(final int damage) {
        if (damage <= 0)
            return;
        publish(PlayerStatusEvent.damageBlocked(this, damage));
    }

    /**
     * Processes incoming damage and reduces lives.
     *
     * @param damage
     *            Amount of damage to apply.
     * @return Whether damage was applied.
     */
    public final boolean takeDamage(final int damage) {
        if (damage <= 0 || !isAlive())
            return false;

        this.lives = Math.max(0, this.lives - damage);
        publish(PlayerStatusEvent.damageTaken(this, damage));
        if (!isAlive())
            updateSlowDebuff();
        return true;
    }

    /**
     * Grants one life when the player is alive and below the configured maximum.
     * A player with no lives cannot be revived; the game-over flow has already
     * ended level progression at that point.
     *
     * @return Whether a life was added.
     */
    public final boolean gainLife() {
        if (!isAlive() || this.lives >= this.maxLives)
            return false;

        this.lives++;
        publish(PlayerStatusEvent.lifeGained(this));
        return true;
    }

    /**
     * Reads the clock the slow is measured against. Tests override this to
     * reach the expiry boundary without waiting.
     *
     * @return Current time in milliseconds.
     */
    long currentTimeMillis() {
        return System.currentTimeMillis();
    }

    /** @return Current number of lives. */
    public final int getLives() {
        return this.lives;
    }

    /** @return Maximum number of lives. */
    public final int getMaxLives() {
        return this.maxLives;
    }

    /**
     * Shifts active timed effects forward by a paused duration so paused time
     * does not expire the slow debuff.
     *
     * @param deltaMillis
     *            Paused duration in milliseconds; non-positive values are ignored.
     */
    public final void shiftTimers(final long deltaMillis) {
        if (deltaMillis > 0 && this.slowExpiryTime > 0)
            this.slowExpiryTime += deltaMillis;
    }

    /** @return Whether at least one life remains. */
    public final boolean isAlive() {
        return this.lives > 0;
    }
}
