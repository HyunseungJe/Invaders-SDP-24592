package entity;

import event.GameplayEvent;

/**
 * Player status event sent to other systems. Every event carries the lives
 * left and the maximum lives, so a listener can redraw the lives portion of
 * the HUD from one event without reading the status back.
 *
 * Player Status &amp; Buff/Debuff 1.
 */
public final class PlayerStatusEvent implements GameplayEvent {

    /** Kinds of player status events. */
    public enum Type {
        /** A hit got through and cost the player at least one life. */
        DAMAGE_TAKEN("PlayerDamaged"),
        /** A hit was absorbed by an external protection, so no life was lost. */
        DAMAGE_BLOCKED("PlayerDamageBlocked"),
        /** The player gained a life. */
        LIFE_GAINED("PlayerLifeGained"),
        /** A movement slow started. */
        SLOW_STARTED("PlayerSlowStarted"),
        /** An active movement slow was refreshed. */
        SLOW_REFRESHED("PlayerSlowRefreshed"),
        /** A movement slow ended or was cleared. */
        SLOW_ENDED("PlayerSlowEnded");

        /** Name of the event as written in the log. */
        private final String eventName;

        Type(final String eventName) {
            this.eventName = eventName;
        }

        public String getEventName() {
            return this.eventName;
        }
    }

    /** Kind of event. */
    private final Type type;
    /** Lives left after the event. */
    private final int lives;
    /** Maximum number of lives. */
    private final int maxLives;
    /** Damage carried by the hit, for DAMAGE_TAKEN and DAMAGE_BLOCKED. */
    private final int damageAmount;
    /** Whether a slow was active at this event's snapshot. */
    private final boolean slowActive;
    /** Slow time left at this event's snapshot, in milliseconds. */
    private final int slowRemainingMillis;

    private PlayerStatusEvent(final Type type, final PlayerStatus status,
            final int damageAmount) {
        this.type = type;
        this.lives = status.getLives();
        this.maxLives = status.getMaxLives();
        this.damageAmount = damageAmount;
        long now = status.currentTimeMillis();
        this.slowActive = type != Type.SLOW_ENDED
                && status.isSlowActiveAt(now);
        this.slowRemainingMillis = this.slowActive
                ? status.getSlowRemainingMillisAt(now) : 0;
    }

    static PlayerStatusEvent damageTaken(final PlayerStatus status,
            final int damage) {
        return new PlayerStatusEvent(Type.DAMAGE_TAKEN, status, damage);
    }

    static PlayerStatusEvent damageBlocked(final PlayerStatus status,
            final int damage) {
        return new PlayerStatusEvent(Type.DAMAGE_BLOCKED, status, damage);
    }

    static PlayerStatusEvent lifeGained(final PlayerStatus status) {
        return new PlayerStatusEvent(Type.LIFE_GAINED, status, 0);
    }


    static PlayerStatusEvent slowStarted(final PlayerStatus status) {
        return slowEvent(Type.SLOW_STARTED, status);
    }

    static PlayerStatusEvent slowRefreshed(final PlayerStatus status) {
        return slowEvent(Type.SLOW_REFRESHED, status);
    }

    static PlayerStatusEvent slowEnded(final PlayerStatus status) {
        return new PlayerStatusEvent(Type.SLOW_ENDED, status, 0);
    }

    private static PlayerStatusEvent slowEvent(final Type type,
            final PlayerStatus status) {
        return new PlayerStatusEvent(type, status, 0);
    }

    public Type getType() {
        return this.type;
    }

    /** @return Lives left after the event. */
    public int getLives() {
        return this.lives;
    }

    /** @return Maximum number of lives, for a lives gauge. */
    public int getMaxLives() {
        return this.maxLives;
    }


    /**
     * @return Damage carried by the hit, for {@link Type#DAMAGE_TAKEN} and
     *         {@link Type#DAMAGE_BLOCKED}, and zero for every other kind.
     */
    public int getDamageAmount() {
        return this.damageAmount;
    }

    /**
     * @return Whether slow was active when this event was created, regardless
     *         of the event type. Always false for {@link Type#SLOW_ENDED}.
     */
    public boolean isSlowActive() {
        return this.slowActive;
    }

    /**
     * @return Slow time left at this event's snapshot, in milliseconds, or zero
     *         when slow was inactive or had ended.
     */
    public int getSlowRemainingMillis() {
        return this.slowRemainingMillis;
    }

    /**
     * @return Whether the player still has a life after the event. False only
     *         on the {@link Type#DAMAGE_TAKEN} that spent the last one.
     */
    public boolean isAlive() {
        return this.lives > 0;
    }

    @Override
    public String toString() {
        StringBuilder text = new StringBuilder(this.type.getEventName())
                .append(" [lives ").append(this.lives).append('/')
                .append(this.maxLives);
        if (this.type == Type.DAMAGE_TAKEN
                || this.type == Type.DAMAGE_BLOCKED)
            text.append(", damage ").append(this.damageAmount);
        if (this.slowActive)
            text.append(", slow ").append(this.slowRemainingMillis)
                .append("ms");
        return text.append(']').toString();
    }
}
