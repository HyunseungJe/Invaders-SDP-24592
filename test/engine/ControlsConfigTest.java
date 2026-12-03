package engine;

import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.UUID;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ControlsConfigTest {
    @Test
    void loadingLegacyBindingsKeepsMovementAndFireAndAssignsBothItemKeys()
            throws BackingStoreException {
        Preferences preferences = Preferences.userNodeForPackage(ControlsConfigTest.class)
                .node("test-controls-" + UUID.randomUUID());
        try {
            int[] defaults = ControlsConfig.loadKeys(preferences);
            assertEquals(KeyEvent.VK_Q, defaults[ControlsConfig.SWITCH_SLOT]);
            assertEquals(KeyEvent.VK_E, defaults[ControlsConfig.USE_ITEM]);

            preferences.putInt("left", KeyEvent.VK_Q);
            preferences.putInt("right", KeyEvent.VK_A);
            preferences.putInt("fire", KeyEvent.VK_E);

            int[] keys = ControlsConfig.loadKeys(preferences);
            assertEquals(KeyEvent.VK_Q, keys[ControlsConfig.LEFT]);
            assertEquals(KeyEvent.VK_A, keys[ControlsConfig.RIGHT]);
            assertEquals(KeyEvent.VK_E, keys[ControlsConfig.FIRE]);
            assertEquals(ControlsConfig.ACTION_COUNT, Arrays.stream(keys).distinct().count());

            preferences.putInt("left", KeyEvent.VK_LEFT);
            preferences.putInt("fire", KeyEvent.VK_SPACE);
            keys[ControlsConfig.LEFT] = KeyEvent.VK_LEFT;
            keys[ControlsConfig.FIRE] = KeyEvent.VK_SPACE;
            assertArrayEquals(keys, ControlsConfig.loadKeys(preferences));
        } finally {
            preferences.removeNode();
        }
    }
}
