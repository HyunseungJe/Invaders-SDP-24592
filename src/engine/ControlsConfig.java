package engine;

import java.awt.event.KeyEvent;
import java.util.HashSet;
import java.util.Set;
import java.util.prefs.Preferences;

public final class ControlsConfig {
    public static final int LEFT = 0;
    public static final int RIGHT = 1;
    public static final int FIRE = 2;
    public static final int SWITCH_SLOT = 3;
    public static final int USE_ITEM = 4;
    public static final int ACTION_COUNT = USE_ITEM + 1;

    private static final String[] PREFERENCE_KEYS = {
            "left", "right", "fire", "switchSlot", "useItem"
    };
    private static final int[] DEFAULT_KEYS = {
            KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT, KeyEvent.VK_SPACE,
            KeyEvent.VK_Q, KeyEvent.VK_E
    };
    private static final Preferences PREFS =
            Preferences.userNodeForPackage(ControlsConfig.class);
    private static final int[] keys = loadKeys(PREFS);

    private ControlsConfig() {
    }

    public static synchronized int getKey(final int action) {
        return isAction(action) ? keys[action] : KeyEvent.VK_UNDEFINED;
    }

    public static synchronized boolean setKey(final int action, final int keyCode) {
        if (!isAction(action) || !isAssignable(keyCode)
                || isAssignedToAnotherAction(action, keyCode)) {
            return false;
        }

        if (keys[action] != keyCode) {
            PREFS.putInt(PREFERENCE_KEYS[action], keyCode);
            keys[action] = keyCode;
        }
        return true;
    }

    public static synchronized boolean isKeyAssigned(final int keyCode) {
        return isAssignedToAnotherAction(-1, keyCode);
    }

    private static boolean isAssignedToAnotherAction(final int action, final int keyCode) {
        for (int other = 0; other < ACTION_COUNT; other++) {
            if (other != action && keys[other] == keyCode)
                return true;
        }
        return false;
    }

    static int[] loadKeys(final Preferences preferences) {
        int[] loadedKeys = new int[ACTION_COUNT];
        Set<Integer> assignedKeys = new HashSet<>();

        // Preserve existing movement and fire keys before checking the newer item keys.
        for (int action = 0; action < ACTION_COUNT; action++) {
            int keyCode = preferences.getInt(PREFERENCE_KEYS[action], DEFAULT_KEYS[action]);
            if (isAssignable(keyCode) && assignedKeys.add(keyCode))
                loadedKeys[action] = keyCode;
        }

        // Reserve all valid bindings before choosing fallbacks for missing or conflicting ones.
        for (int action = 0; action < ACTION_COUNT; action++) {
            if (loadedKeys[action] != KeyEvent.VK_UNDEFINED)
                continue;

            int keyCode = DEFAULT_KEYS[action];
            if (!assignedKeys.add(keyCode)) {
                keyCode = KeyEvent.VK_A;
                while (!assignedKeys.add(keyCode))
                    keyCode++;
            }
            loadedKeys[action] = keyCode;
            preferences.putInt(PREFERENCE_KEYS[action], keyCode);
        }
        return loadedKeys;
    }

    private static boolean isAction(final int action) {
        return action >= 0 && action < ACTION_COUNT;
    }

    private static boolean isAssignable(final int keyCode) {
        return keyCode > KeyEvent.VK_UNDEFINED && keyCode < InputManager.NUM_KEYS
                && keyCode != KeyEvent.VK_ESCAPE;
    }
}
