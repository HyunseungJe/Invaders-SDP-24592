package entity;

import audio.AudioManager;
/**
 * Orbital Annihilator (Doomsday Laser). Each use starts a 1.5 s charge,
 * followed by a 2 s vertical piercing beam from the ship.
 */
public class OrbitalAnnihilator {

    public static final int CHARGE_DURATION = 1500;
    public static final int BEAM_DURATION = 2000;
    public static final int BEAM_WIDTH = 24;
    /** Level in which the item can drop. */
    public static final int REQUIRED_LEVEL = 7;

    private enum State { IDLE, CHARGING, FIRING }

    private State state = State.IDLE;
    private long phaseStart;
    private Long pausedAtMillis;

    /** Starts charging if there is no charge or beam already in progress. */
    public final boolean trigger() {
        if (this.state != State.IDLE)
            return false;
        this.state = State.CHARGING;
        this.phaseStart = System.currentTimeMillis();
        this.pausedAtMillis = null;
        AudioManager.playSFX("audio/sfx/item_laser_charge.wav");
        return true;
    }

    /** Freezes charge or beam progress until {@link #resume()} is called. */
    public final void pause() {
        if (this.state != State.IDLE && this.pausedAtMillis == null)
            this.pausedAtMillis = System.currentTimeMillis();
    }

    /** Shifts phase start forward by paused duration when resuming. */
    public final void resume() {
        if (this.pausedAtMillis == null)
            return;
        long deltaMillis = System.currentTimeMillis() - this.pausedAtMillis;
        this.pausedAtMillis = null;
        if (deltaMillis > 0 && this.state != State.IDLE)
            this.phaseStart += deltaMillis;
    }

    /** Starts the beam at full charge and ends it when its duration elapses. */
    public final void update() {
        long elapsed = System.currentTimeMillis() - this.phaseStart;
        if (this.state == State.CHARGING && elapsed >= CHARGE_DURATION) {
            this.state = State.FIRING;
            this.phaseStart = System.currentTimeMillis();
            AudioManager.playSFX("audio/sfx/item_laser_beam.wav");
        } else if (this.state == State.FIRING && elapsed >= BEAM_DURATION) {
            this.state = State.IDLE;
        }
    }

    /** Cancels a charge when the ship takes a hit. */
    public final void cancelCharge() {
        if (this.state == State.CHARGING) {
            AudioManager.playSFX("audio/sfx/item_laser_cancel.wav");
            this.state = State.IDLE;
            this.pausedAtMillis = null;
        }
    }

    public final boolean isCharging() {
        return this.state == State.CHARGING;
    }

    public final boolean isFiring() {
        return this.state == State.FIRING;
    }

    /** Progress of the charging phase, between 0 and 1. */
    public final float getChargeProgress() {
        if (this.state != State.CHARGING)
            return this.state == State.FIRING ? 1f : 0f;
        long now = this.pausedAtMillis != null
                ? this.pausedAtMillis : System.currentTimeMillis();
        float progress = (now - this.phaseStart)
                / (float) CHARGE_DURATION;
        return Math.max(0f, Math.min(1f, progress));
    }

    public static int getBeamLeft(final Ship ship) {
        return ship.getPositionX() + ship.getWidth() / 2 - BEAM_WIDTH / 2;
    }

    public static int getBeamRight(final Ship ship) {
        return getBeamLeft(ship) + BEAM_WIDTH;
    }

    /** True if the entity is inside the beam corridor (above the ship). */
    public static boolean hits(final Ship ship, final Entity target) {
        return target.getPositionX() < getBeamRight(ship)
                && target.getPositionX() + target.getWidth() > getBeamLeft(ship)
                && target.getPositionY() < ship.getPositionY();
    }
}
