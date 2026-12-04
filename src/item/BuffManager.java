package item;

import audio.AudioManager;
import entity.item.Item;
import entity.item.ItemEffectContext;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.LongSupplier;

public class BuffManager {

    private static final class ActiveBuff {
        private final Item item;
        private long expirationTime;

        private ActiveBuff(final Item item, final long expirationTime) {
            this.item = item;
            this.expirationTime = expirationTime;
        }
    }

    private final Map<Class<? extends Item>, ActiveBuff> activeBuffs;
    private final LongSupplier currentTimeMillis;
    private Long pausedAtMillis;

    public BuffManager() {
        this(System::currentTimeMillis);
    }

    BuffManager(final LongSupplier currentTimeMillis) {
        this.activeBuffs = new HashMap<>();
        this.currentTimeMillis = currentTimeMillis;
    }

    /** Freezes active buff timers until {@link #resume()} is called. */
    public void pause() {
        if (this.pausedAtMillis == null) {
            this.pausedAtMillis = this.currentTimeMillis.getAsLong();
        }
    }

    /** Resumes paused buff timers, shifting expirations forward by the paused duration. */
    public void resume() {
        if (this.pausedAtMillis == null) {
            return;
        }
        long deltaMillis = this.currentTimeMillis.getAsLong() - this.pausedAtMillis;
        this.pausedAtMillis = null;
        if (deltaMillis > 0) {
            for (ActiveBuff buff : this.activeBuffs.values()) {
                buff.expirationTime += deltaMillis;
            }
        }
    }

    /** Returns whether a timed effect started or was refreshed. */
    public boolean activate(final Item item, final ItemEffectContext context) {
        if (item == null || !item.isTimed()) {
            return false;
        }

        Class<? extends Item> kind = item.getClass();
        ActiveBuff existing = this.activeBuffs.get(kind);
        if (existing != null
            && item.getReapplyPolicy() == Item.ReapplyPolicy.IGNORE) {
            return false;
        }

        if (!item.applyEffect(context)) {
            return false;
        }
        long expirationTime = this.currentTimeMillis.getAsLong()
                + item.getDuration();
        this.activeBuffs.put(kind, new ActiveBuff(item, expirationTime));
        return true;
    }

    public void update(final ItemEffectContext context) {
        long currentTime = this.currentTimeMillis.getAsLong();
        Iterator<ActiveBuff> iterator = this.activeBuffs.values().iterator();

        while (iterator.hasNext()) {
            ActiveBuff buff = iterator.next();
            if (currentTime >= buff.expirationTime) {
                AudioManager.playSFX(buff.item.getExpirySoundPath());
                buff.item.removeEffect(context);
                iterator.remove();
            }
        }
    }

    public void resetAllBuffs(final ItemEffectContext context) {
        for (ActiveBuff buff : this.activeBuffs.values()) {
            buff.item.removeEffect(context);
        }
        this.activeBuffs.clear();
        this.pausedAtMillis = null;
    }

    public Map<String, Long> getActiveBuffsRemainingTime() {
        Map<String, Long> remainingTimes = new HashMap<>();
        long currentTime = this.pausedAtMillis != null
                ? this.pausedAtMillis : this.currentTimeMillis.getAsLong();

        for (ActiveBuff buff : this.activeBuffs.values()) {
            long remainingMillis = buff.expirationTime - currentTime;
            if (remainingMillis > 0) {
                long remainingSeconds = 1 + (remainingMillis - 1) / 1000;
                remainingTimes.put(buff.item.getName(), remainingSeconds);
            }
        }

        return remainingTimes;
    }
}
