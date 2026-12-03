package hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Builds the HUD lines for the buffs currently active. */
public final class BuffHud {

    /** At or below this many remaining seconds, the line is highlighted. */
    private static final long WARNING_THRESHOLD_SECONDS = 2;

    /** One active timed effect and its HUD presentation state. */
    public static final class Indicator {
        private final String name;
        private final long remainingSeconds;

        private Indicator(final String name, final long remainingSeconds) {
            this.name = name;
            this.remainingSeconds = remainingSeconds;
        }

        public String getText() {
            return this.name + ": " + this.remainingSeconds + "s";
        }

        public boolean isWarning() {
            return this.remainingSeconds <= WARNING_THRESHOLD_SECONDS;
        }
    }

    private BuffHud() {
    }

    public static List<Indicator> buildIndicators(
            final Map<String, Long> remaining) {
        List<Map.Entry<String, Long>> entries =
                new ArrayList<Map.Entry<String, Long>>(remaining.entrySet());
        entries.removeIf(entry -> entry.getValue() <= 0);
        entries.sort((left, right) -> {
            int timeOrder = left.getValue().compareTo(right.getValue());
            return timeOrder != 0 ? timeOrder
                    : left.getKey().compareTo(right.getKey());
        });

        List<Indicator> indicators = new ArrayList<Indicator>();
        for (Map.Entry<String, Long> entry : entries) {
            indicators.add(new Indicator(entry.getKey(), entry.getValue()));
        }
        return indicators;
    }
}
