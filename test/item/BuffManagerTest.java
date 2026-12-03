package item;

import engine.DrawManager.SpriteType;
import entity.item.Item;
import entity.item.ItemEffectContext;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuffManagerTest {

    private static class TestBuff extends Item {
        private final long duration;
        private final String name;
        int applications;
        int removals;

        TestBuff(final String name, final long duration) {
            super(0, 0, 1, 1, SpriteType.EnergyShield);
            this.name = name;
            this.duration = duration;
        }

        @Override
        public boolean applyEffect(final ItemEffectContext context) {
            this.applications++;
            return true;
        }

        @Override
        public void removeEffect(final ItemEffectContext context) {
            this.removals++;
        }

        @Override
        public long getDuration() {
            return this.duration;
        }

        @Override
        public String getName() {
            return this.name;
        }
    }

    private static final class SecondTestBuff extends TestBuff {
        SecondTestBuff(final String name, final long duration) {
            super(name, duration);
        }
    }

    private static final class IgnoredTestBuff extends TestBuff {
        IgnoredTestBuff(final String name, final long duration) {
            super(name, duration);
        }

        @Override
        public ReapplyPolicy getReapplyPolicy() {
            return ReapplyPolicy.IGNORE;
        }
    }

    @Test
    void countdownRoundsUpAndDisappearsAtExpiry() {
        AtomicLong now = new AtomicLong(10000L);
        BuffManager manager = new BuffManager(now::get);
        TestBuff buff = new TestBuff("Shield", 2501L);

        assertTrue(manager.activate(buff, null));
        assertEquals(3L, manager.getActiveBuffsRemainingTime().get("Shield"));

        now.addAndGet(501L);
        assertEquals(2L, manager.getActiveBuffsRemainingTime().get("Shield"));
        now.addAndGet(1999L);
        assertEquals(1L, manager.getActiveBuffsRemainingTime().get("Shield"));

        now.incrementAndGet();
        assertTrue(manager.getActiveBuffsRemainingTime().isEmpty());
        manager.update(null);
        assertEquals(1, buff.removals);
        assertTrue(manager.getActiveBuffsRemainingTime().isEmpty());
    }

    @Test
    void independentBuffsRefreshAndResetSeparately() {
        AtomicLong now = new AtomicLong(5000L);
        BuffManager manager = new BuffManager(now::get);
        TestBuff shield = new TestBuff("Shield", 3000L);
        SecondTestBuff hyperfire = new SecondTestBuff("Hyperfire", 5000L);

        assertTrue(manager.activate(shield, null));
        now.addAndGet(1000L);
        assertTrue(manager.activate(shield, null));
        assertTrue(manager.activate(hyperfire, null));

        Map<String, Long> remaining = manager.getActiveBuffsRemainingTime();
        assertEquals(3L, remaining.get("Shield"));
        assertEquals(5L, remaining.get("Hyperfire"));
        assertEquals(2, remaining.size());
        assertEquals(2, shield.applications);

        now.addAndGet(3000L);
        remaining = manager.getActiveBuffsRemainingTime();
        assertFalse(remaining.containsKey("Shield"));
        assertEquals(2L, remaining.get("Hyperfire"));
        manager.update(null);
        assertEquals(1, shield.removals);
        assertEquals(0, hyperfire.removals);

        manager.resetAllBuffs(null);
        assertTrue(manager.getActiveBuffsRemainingTime().isEmpty());
        assertEquals(1, hyperfire.removals);
    }

    @Test
    void ignoredBuffReapplicationDoesNotChangeItsCountdown() {
        AtomicLong now = new AtomicLong(100L);
        BuffManager manager = new BuffManager(now::get);
        IgnoredTestBuff buff = new IgnoredTestBuff("Shield", 3000L);

        assertTrue(manager.activate(buff, null));
        now.addAndGet(1000L);
        assertFalse(manager.activate(buff, null));

        assertEquals(2L, manager.getActiveBuffsRemainingTime().get("Shield"));
        assertEquals(1, buff.applications);
    }
}
