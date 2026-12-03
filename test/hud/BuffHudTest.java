package hud;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuffHudTest {

    @Test
    void indicatorsShowSecondsSortByTimeAndHighlightLowDurations() {
        Map<String, Long> remaining = new HashMap<String, Long>();
        remaining.put("Hyperfire", 8L);
        remaining.put("Twin Cannon", 2L);
        remaining.put("Energy Shield", 3L);
        remaining.put("Expired", 0L);

        List<BuffHud.Indicator> indicators = BuffHud.buildIndicators(remaining);

        assertEquals(3, indicators.size());
        assertEquals("Twin Cannon: 2s", indicators.get(0).getText());
        assertTrue(indicators.get(0).isWarning());
        assertEquals("Energy Shield: 3s", indicators.get(1).getText());
        assertFalse(indicators.get(1).isWarning());
        assertEquals("Hyperfire: 8s", indicators.get(2).getText());
        assertFalse(indicators.get(2).isWarning());
    }

    @Test
    void indicatorsWithEqualDurationsSortByName() {
        Map<String, Long> remaining = new HashMap<String, Long>();
        remaining.put("Twin Cannon", 4L);
        remaining.put("Hyperfire", 4L);

        List<BuffHud.Indicator> indicators = BuffHud.buildIndicators(remaining);

        assertEquals("Hyperfire: 4s", indicators.get(0).getText());
        assertEquals("Twin Cannon: 4s", indicators.get(1).getText());
    }
}
