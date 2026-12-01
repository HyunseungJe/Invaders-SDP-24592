package entity;

import java.util.ArrayList;
import java.util.List;

/** Deterministic checks for the player status events. */
public final class PlayerStatusEventTest {

    /** Player status driven by a clock the test moves by hand. */
    private static final class FakeClockStatus extends PlayerStatus {

        /** Current value of the fake clock, in milliseconds. */
        private long now;

        private FakeClockStatus(final int initialLives, final int maxLives) {
            super(initialLives, maxLives);
            this.now = 1000000L;
        }

        @Override
        long currentTimeMillis() {
            return this.now;
        }

        /**
         * Moves the fake clock forward.
         *
         * @param milliseconds
         *            Amount of time to advance.
         */
        private void advance(final long milliseconds) {
            this.now += milliseconds;
        }
    }

    /** Listener that keeps every event it receives, in order. */
    private static final class Recorder implements PlayerStatusListener {

        /** Events received so far. */
        private final List<PlayerStatusEvent> events =
                new ArrayList<PlayerStatusEvent>();

        @Override
        public void onPlayerStatusEvent(final PlayerStatusEvent event) {
            this.events.add(event);
        }

        /** @return Kinds received so far, as one comma-separated string. */
        private String kinds() {
            StringBuilder text = new StringBuilder();
            for (PlayerStatusEvent event : this.events) {
                if (text.length() > 0)
                    text.append(',');
                text.append(event.getType().name());
            }
            return text.toString();
        }

        /** @return The only event received, failing if there is not exactly
         *          one. */
        private PlayerStatusEvent single() {
            check(this.events.size() == 1,
                    "Expected exactly one event but got [" + kinds() + "]");
            return this.events.get(0);
        }

        private void clear() {
            this.events.clear();
        }
    }

    private PlayerStatusEventTest() {
    }

    private static void check(final boolean condition, final String message) {
        if (!condition)
            throw new AssertionError(message);
    }

    /**
     * Fails unless the recorder received exactly the given kinds, in order.
     *
     * @param recorder
     *            Recorder to inspect.
     * @param expected
     *            Comma-separated kinds, as named by the enum.
     */
    private static void checkKinds(final Recorder recorder,
            final String expected) {
        check(expected.equals(recorder.kinds()),
                "Expected [" + expected + "] but got [" + recorder.kinds()
                        + "]");
    }

    public static void main(final String[] args) {
        checkDamageEvent();
        checkBlockedDamageEvent();
        checkLifeEvents();
        checkSlowStartRefreshAndExpiry();
        checkSlowGettersAreReadOnlyAtExpiry();
        checkSlowCanBeCleared();
        checkSlowEndsOnDeath();
        checkExistingEventsSnapshotSlowState();
        checkIgnoredChangesAreSilent();
        checkEventPayload();
        checkListenerRegistration();

        System.out.println("Player status event checks passed.");
    }

    /** A hit that gets through is announced with the lives left. */
    private static void checkDamageEvent() {
        PlayerStatus status = new FakeClockStatus(3, 3);
        Recorder recorder = new Recorder();
        status.addListener(recorder);

        check(status.takeDamage(1), "The hit applies");
        checkKinds(recorder, "DAMAGE_TAKEN");
        check(recorder.single().getLives() == 2,
                "The event carries the lives left after the hit");
        check(recorder.single().getDamageAmount() == 1,
                "The event carries the damage");
        check(recorder.single().isAlive(), "Two lives left is alive");
    }

    /** A hit absorbed outside PlayerStatus is announced as its own kind. */
    private static void checkBlockedDamageEvent() {
        PlayerStatus status = new FakeClockStatus(3, 3);

        Recorder recorder = new Recorder();
        status.addListener(recorder);

        status.announceDamageBlocked(50);
        checkKinds(recorder, "DAMAGE_BLOCKED");
        check(recorder.single().getLives() == 3, "No life was lost");
        check(recorder.single().getDamageAmount() == 50,
                "The blocked event still carries the damage");
    }

    /** A granted life is announced; one refused at the maximum is not. */
    private static void checkLifeEvents() {
        PlayerStatus status = new FakeClockStatus(2, 3);
        Recorder recorder = new Recorder();
        status.addListener(recorder);

        check(status.gainLife(), "A life is granted below the maximum");
        checkKinds(recorder, "LIFE_GAINED");
        check(recorder.single().getLives() == 3,
                "The event carries the new total");

        recorder.clear();
        check(!status.gainLife(), "No life is granted at the maximum");
        checkKinds(recorder, "");
    }

    /** Slow lifecycle events carry one immutable state snapshot each. */
    private static void checkSlowStartRefreshAndExpiry() {
        FakeClockStatus status = new FakeClockStatus(3, 3);
        Recorder recorder = new Recorder();
        status.addListener(recorder);
        Ship ship = new Ship(100, 100);

        check(status.applySlow(ship)
                == PlayerStatus.SlowApplicationResult.STARTED,
                "The initial slow starts");
        checkKinds(recorder, "SLOW_STARTED");
        PlayerStatusEvent started = recorder.single();
        check(started.isSlowActive()
                && started.getSlowRemainingMillis()
                        == PlayerStatus.getSlowDuration(),
                "SLOW_STARTED carries the active state and full duration");
        check(started.getLives() == 3 && started.getMaxLives() == 3,
                "Slow events retain the existing life snapshot");

        recorder.clear();
        status.advance(1000);
        check(status.applySlow(ship)
                == PlayerStatus.SlowApplicationResult.REFRESHED,
                "A second slow refreshes the first");
        checkKinds(recorder, "SLOW_REFRESHED");
        check(recorder.single().isSlowActive()
                && recorder.single().getSlowRemainingMillis()
                        == PlayerStatus.getSlowDuration(),
                "SLOW_REFRESHED carries the restarted duration");

        recorder.clear();
        status.advance(PlayerStatus.getSlowDuration() - 1);
        status.update();
        checkKinds(recorder, "");
        status.advance(1);
        status.update();
        checkKinds(recorder, "SLOW_ENDED");
        PlayerStatusEvent ended = recorder.single();
        check(!ended.isSlowActive()
                && ended.getSlowRemainingMillis() == 0,
                "SLOW_ENDED records an inactive state and zero time");

        recorder.clear();
        status.update();
        checkKinds(recorder, "");
    }

    /** Reading expired slow state must not perform its transition or publish. */
    private static void checkSlowGettersAreReadOnlyAtExpiry() {
        FakeClockStatus status = new FakeClockStatus(3, 3);
        Recorder recorder = new Recorder();
        Ship ship = new Ship(100, 100);
        status.addListener(recorder);
        status.applySlow(ship);
        recorder.clear();

        status.advance(PlayerStatus.getSlowDuration());
        check(!status.isSlowActive(),
                "The slow getter reports inactive at the expiry boundary");
        check(status.getSlowRemainingMillis() == 0,
                "The remaining-time getter reports zero at expiry");
        checkKinds(recorder, "");
        ship.moveRight();
        check(ship.getPositionX() == 101,
                "A getter does not clear the ship's slow modifier");

        status.update();
        checkKinds(recorder, "SLOW_ENDED");
        ship.moveRight();
        check(ship.getPositionX() == 103,
                "The update transition restores normal movement");
        status.update();
        checkKinds(recorder, "SLOW_ENDED");
    }

    /** Clearing an active slow ends it once and restores normal movement. */
    private static void checkSlowCanBeCleared() {
        FakeClockStatus status = new FakeClockStatus(3, 3);
        Recorder recorder = new Recorder();
        status.addListener(recorder);
        Ship ship = new Ship(100, 100);

        status.applySlow(ship);
        recorder.clear();
        status.clearSlowDebuff();
        checkKinds(recorder, "SLOW_ENDED");
        check(!recorder.single().isSlowActive()
                && recorder.single().getSlowRemainingMillis() == 0,
                "A cleared slow reports its ended state");
        int position = ship.getPositionX();
        ship.moveRight();
        check(ship.getPositionX() == position + ship.getBaseSpeed(),
                "Clearing slow restores normal movement");

        recorder.clear();
        status.clearSlowDebuff();
        checkKinds(recorder, "");
    }

    /** Losing the last life immediately ends slow after the damage event. */
    private static void checkSlowEndsOnDeath() {
        FakeClockStatus status = new FakeClockStatus(1, 3);
        Recorder recorder = new Recorder();
        status.addListener(recorder);
        Ship ship = new Ship(100, 100);
        status.applySlow(ship);
        recorder.clear();

        check(status.takeDamage(1), "The last life is lost");
        checkKinds(recorder, "DAMAGE_TAKEN,SLOW_ENDED");
        check(!recorder.events.get(1).isSlowActive()
                && recorder.events.get(1).getSlowRemainingMillis() == 0,
                "Death ends slow with a zero-duration snapshot");
        recorder.clear();
        status.update();
        checkKinds(recorder, "");
    }

    /** Existing event kinds also carry the slow state at their creation time. */
    private static void checkExistingEventsSnapshotSlowState() {
        FakeClockStatus status = new FakeClockStatus(2, 4);
        Recorder recorder = new Recorder();
        Ship ship = new Ship(100, 100);
        status.addListener(recorder);
        status.applySlow(ship);
        recorder.clear();

        status.advance(500);
        check(status.gainLife(), "A life is gained while slow is active");
        checkKinds(recorder, "LIFE_GAINED");
        checkSlowSnapshot(recorder.single(), 1500,
                "LIFE_GAINED retains the active slow snapshot");

        recorder.clear();
        check(status.takeDamage(1), "Damage is accepted while slow is active");
        checkKinds(recorder, "DAMAGE_TAKEN");
        checkSlowSnapshot(recorder.single(), 1500,
                "DAMAGE_TAKEN retains the active slow snapshot");
    }

    private static void checkSlowSnapshot(final PlayerStatusEvent event,
            final int expectedRemaining, final String message) {
        check(event.isSlowActive() == (expectedRemaining > 0)
                && event.getSlowRemainingMillis() == expectedRemaining, message);
    }

    /** Calls that change nothing send nothing. */
    private static void checkIgnoredChangesAreSilent() {
        PlayerStatus status = new FakeClockStatus(1, 3);
        Recorder recorder = new Recorder();
        status.addListener(recorder);

        check(!status.takeDamage(0), "Zero damage is ignored");
        check(!status.takeDamage(-1), "Negative damage is ignored");
        checkKinds(recorder, "");

        check(status.takeDamage(1), "The last life is spent");
        checkKinds(recorder, "DAMAGE_TAKEN");
        check(!recorder.single().isAlive(),
                "The event that spends the last life reports a dead player");

        recorder.clear();
        check(!status.takeDamage(1), "A dead player takes no more damage");
        check(!status.gainLife(), "A dead player cannot be revived");
        checkKinds(recorder, "");
    }

    /** Every event carries the whole player part of the HUD. */
    private static void checkEventPayload() {
        FakeClockStatus status = new FakeClockStatus(2, 3);
        Recorder recorder = new Recorder();
        status.addListener(recorder);

        status.gainLife();
        PlayerStatusEvent event = recorder.single();
        check(event.getType() == PlayerStatusEvent.Type.LIFE_GAINED,
                "The kind is readable");
        check(event.getLives() == 3, "Lives are carried");
        check(event.getMaxLives() == 3, "Maximum lives are carried");
        check(event.getDamageAmount() == 0,
                "A life event carries no damage");
        check(event.toString().contains("PlayerLifeGained"),
                "The log line names the event");
        check(event.toString().contains("3/3"),
                "The log line carries the lives");
    }

    /** Registration rules: no duplicates, no nulls, removal works. */
    private static void checkListenerRegistration() {
        PlayerStatus status = new FakeClockStatus(2, 3);
        final Recorder recorder = new Recorder();

        status.addListener(null);
        status.addListener(recorder);
        status.addListener(recorder);

        status.gainLife();
        checkKinds(recorder, "LIFE_GAINED");

        recorder.clear();
        status.removeListener(recorder);
        status.takeDamage(1);
        checkKinds(recorder, "");

        // A listener that removes itself while being called must not break
        // the delivery that is under way.
        final PlayerStatus selfRemoving = new FakeClockStatus(2, 3);
        selfRemoving.addListener(new PlayerStatusListener() {
            @Override
            public void onPlayerStatusEvent(final PlayerStatusEvent event) {
                selfRemoving.removeListener(this);
                recorder.onPlayerStatusEvent(event);
            }
        });
        selfRemoving.gainLife();
        selfRemoving.takeDamage(1);
        checkKinds(recorder, "LIFE_GAINED");
    }
}
