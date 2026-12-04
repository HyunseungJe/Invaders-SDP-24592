package screen;

import java.awt.Canvas;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import audio.AudioControls;
import audio.AudioManager;
import engine.ControlsConfig;
import engine.Cooldown;
import engine.Core;
import engine.GameSettings;
import engine.GameState;
import engine.InputManager;
import entity.OrbitalAnnihilator;
import entity.PlayerStatus;
import entity.Ship;
import entity.item.Hyperfire;
import entity.item.ItemEffectContext;
import item.BuffManager;
import level.EnemyCell;
import level.LevelDefinition;
import level.WaveDefinition;
import records.RunSession;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PauseMenuTest {

    private final Canvas inputSource = new Canvas();
    private final InputManager input = Core.getInputManager();
    private int previousLeftKey;
    private int previousRightKey;
    private int previousFireKey;
    private int previousSwitchKey;
    private int previousUseKey;
    private int previousBGMVolume;
    private int savedBGMVolume;
    private int previousSFXVolume;
    private int savedSFXVolume;
    private boolean previousMute;

    @BeforeEach
    void setUp() {
        previousLeftKey = ControlsConfig.getKey(ControlsConfig.LEFT);
        previousRightKey = ControlsConfig.getKey(ControlsConfig.RIGHT);
        previousFireKey = ControlsConfig.getKey(ControlsConfig.FIRE);
        previousSwitchKey = ControlsConfig.getKey(ControlsConfig.SWITCH_SLOT);
        previousUseKey = ControlsConfig.getKey(ControlsConfig.USE_ITEM);
        previousBGMVolume = AudioManager.getBGMVolume();
        savedBGMVolume = AudioControls.loadBGMVolume();
        previousSFXVolume = AudioManager.getSFXVolume();
        savedSFXVolume = AudioControls.loadSFXVolume();
        previousMute = AudioManager.isMuted();
        AudioManager.setMuted(true);
        ControlsConfig.setKey(ControlsConfig.LEFT, KeyEvent.VK_LEFT);
        ControlsConfig.setKey(ControlsConfig.RIGHT, KeyEvent.VK_RIGHT);
        ControlsConfig.setKey(ControlsConfig.FIRE, KeyEvent.VK_SPACE);
        releaseInput();
    }

    @AfterEach
    void cleanUp() {
        releaseInput();
        ControlsConfig.setKey(ControlsConfig.LEFT, previousLeftKey);
        ControlsConfig.setKey(ControlsConfig.RIGHT, previousRightKey);
        ControlsConfig.setKey(ControlsConfig.FIRE, previousFireKey);
        ControlsConfig.setKey(ControlsConfig.SWITCH_SLOT, previousSwitchKey);
        ControlsConfig.setKey(ControlsConfig.USE_ITEM, previousUseKey);
        AudioManager.setBGMVolume(savedBGMVolume);
        AudioControls.saveBGMVolume();
        AudioManager.setBGMVolume(previousBGMVolume);
        AudioManager.setSFXVolume(savedSFXVolume);
        AudioControls.saveSFXVolume();
        AudioManager.setSFXVolume(previousSFXVolume);
        AudioManager.setMuted(previousMute);
    }

    @Test
    void escapeOnlyTogglesPauseAndEdgeTriggersWithoutBouncing() throws Exception {
        GameScreen screen = activeCampaignScreen(null);

        // P key must not pause.
        key(KeyEvent.VK_P, true);
        screen.update();
        assertFalse(screen.isPaused());
        key(KeyEvent.VK_P, false);
        screen.update();

        // ESC pauses and holding ESC across frames must not bounce back to gameplay.
        key(KeyEvent.VK_ESCAPE, true);
        screen.update();
        assertTrue(screen.isPaused());
        assertFalse(screen.shouldUpdateBackground());
        assertSame(PauseMenu.View.ROOT, screen.getPauseMenu().getView());

        readyPauseSelection(screen);
        screen.update();
        assertTrue(screen.isPaused());

        // Release ESC, then press ESC again to resume.
        key(KeyEvent.VK_ESCAPE, false);
        screen.update();
        assertTrue(screen.isPaused());

        readyPauseSelection(screen);
        key(KeyEvent.VK_ESCAPE, true);
        screen.update();
        assertFalse(screen.isPaused());
        assertTrue(screen.shouldUpdateBackground());

        // Keeping ESC held on the next gameplay frame must not re-pause.
        screen.update();
        assertFalse(screen.isPaused());
    }

    @Test
    void pauseIsBlockedDuringCountdownAfterFinishAndInCustomLevels() throws Exception {
        // Countdown still active.
        GameScreen countdownScreen = GameScreenFixtures.gameScreen(
                new GameState(1, 0, 3, 0, 0), new GameSettings(5, 4, 60, 2000),
                false, 448, 520, 60);
        countdownScreen.initialize();
        countdownScreen.isRunning = true;
        key(KeyEvent.VK_ESCAPE, true);
        countdownScreen.update();
        assertFalse(countdownScreen.isPaused());
        releaseInput();

        // Stage already finished.
        GameScreen finishedScreen = activeCampaignScreen(null);
        setField(finishedScreen, "levelFinished", true);
        key(KeyEvent.VK_ESCAPE, true);
        finishedScreen.update();
        assertFalse(finishedScreen.isPaused());
        releaseInput();

        // Custom level must not open campaign pause menu.
        WaveDefinition wave = new WaveDefinition("wave-1",
                new EnemyCell[][] {{ new EnemyCell("A", 1) }}, 80, 100, 60, 2000);
        LevelDefinition customLevel = new LevelDefinition(1, "custom-1", "Custom",
                List.of(wave));
        GameScreen customScreen = GameScreen.forCustomLevel(
                new GameState(1, 0, 3, 0, 0), customLevel, 1.0, 448, 520, 60);
        customScreen.initialize();
        customScreen.inputDelay = Core.getCooldown(0);
        customScreen.isRunning = true;
        key(KeyEvent.VK_ESCAPE, true);
        customScreen.update();
        assertFalse(customScreen.isPaused());
    }

    @Test
    void resumeWithFireKeyDoesNotFireOnFirstResumedFrame() throws Exception {
        GameScreen screen = activeCampaignScreen(null);

        tap(screen, KeyEvent.VK_ESCAPE);
        assertTrue(screen.isPaused());
        assertEquals(PauseMenu.RESUME_OPTION,
                screen.getPauseMenu().getActiveSelection().getSelectedIndex());

        // Confirm Resume with Space (default FIRE key) and keep it held into gameplay.
        readyPauseSelection(screen);
        key(KeyEvent.VK_SPACE, true);
        screen.update();
        assertFalse(screen.isPaused());

        screen.update();
        assertEquals(0, screen.getGameState().getBulletsShot(),
                "Holding Space from Resume confirmation must not fire a shot");

        // Releasing and pressing Space again fires normally.
        key(KeyEvent.VK_SPACE, false);
        screen.update();
        key(KeyEvent.VK_SPACE, true);
        screen.update();
        assertTrue(screen.getGameState().getBulletsShot() > 0);
    }

    @Test
    void settingsSubmenuEditsAudioAndControlsAndResumesWithStageIntact() throws Exception {
        AudioManager.setBGMVolume(50);
        AudioManager.setSFXVolume(50);
        AudioManager.setMuted(false);

        GameScreen screen = activeCampaignScreen(null);
        Ship ship = (Ship) readField(screen, "ship");
        int initialShipX = ship.getPositionX();

        // Pause -> Settings.
        tap(screen, KeyEvent.VK_ESCAPE);
        assertTrue(screen.isPaused());
        assertTrue(screen.usesGlobalMuteKey());

        tap(screen, KeyEvent.VK_DOWN);
        assertEquals(PauseMenu.SETTINGS_OPTION,
                screen.getPauseMenu().getActiveSelection().getSelectedIndex());
        tap(screen, KeyEvent.VK_ENTER);
        assertSame(PauseMenu.View.SETTINGS, screen.getPauseMenu().getView());

        // Settings -> Audio: adjust BGM and SFX volumes, check global mute suppression.
        tap(screen, KeyEvent.VK_ENTER);
        assertSame(PauseMenu.View.AUDIO, screen.getPauseMenu().getView());
        assertFalse(screen.usesGlobalMuteKey());

        tap(screen, KeyEvent.VK_RIGHT);
        assertEquals(55, AudioManager.getBGMVolume());

        tap(screen, KeyEvent.VK_DOWN);
        tap(screen, KeyEvent.VK_RIGHT);
        assertEquals(55, AudioManager.getSFXVolume());

        tap(screen, KeyEvent.VK_M);
        assertTrue(AudioManager.isMuted());

        // ESC from Audio returns to Pause Settings, not gameplay.
        tap(screen, KeyEvent.VK_ESCAPE);
        assertTrue(screen.isPaused());
        assertSame(PauseMenu.View.SETTINGS, screen.getPauseMenu().getView());

        // Settings -> Controls: rebind Move Left to an unused letter.
        tap(screen, KeyEvent.VK_DOWN);
        assertEquals(PauseMenu.CONTROLS_OPTION,
                screen.getPauseMenu().getActiveSelection().getSelectedIndex());
        tap(screen, KeyEvent.VK_ENTER);
        assertSame(PauseMenu.View.CONTROLS, screen.getPauseMenu().getView());
        assertTrue(screen.usesGlobalMuteKey());

        // Start capturing key for Move Left (index 0).
        tap(screen, KeyEvent.VK_ENTER);
        assertFalse(screen.usesGlobalMuteKey());

        int newLeftKey = firstUnusedLetter();
        key(newLeftKey, true);
        screen.update();
        assertEquals(newLeftKey, ControlsConfig.getKey(ControlsConfig.LEFT));
        assertTrue(screen.usesGlobalMuteKey());
        key(newLeftKey, false);
        screen.update();

        // ESC -> Pause Settings -> Back -> Pause Root -> Resume.
        tap(screen, KeyEvent.VK_ESCAPE);
        assertSame(PauseMenu.View.SETTINGS, screen.getPauseMenu().getView());
        tap(screen, KeyEvent.VK_ESCAPE);
        assertSame(PauseMenu.View.ROOT, screen.getPauseMenu().getView());
        tap(screen, KeyEvent.VK_UP); // Settings -> Resume
        assertEquals(PauseMenu.RESUME_OPTION,
                screen.getPauseMenu().getActiveSelection().getSelectedIndex());
        tap(screen, KeyEvent.VK_ENTER);
        assertFalse(screen.isPaused());

        // Ship stayed frozen during pause, and newly bound Left key moves it immediately.
        assertEquals(initialShipX, ship.getPositionX());
        key(newLeftKey, true);
        screen.update();
        assertTrue(ship.getPositionX() < initialShipX);
    }

    @Test
    void giveUpConfirmationDefaultsToCancelAndConfirmAbortsToTitle() throws Exception {
        GameScreen screen = activeCampaignScreen(null);

        tap(screen, KeyEvent.VK_ESCAPE);
        tap(screen, KeyEvent.VK_DOWN);
        tap(screen, KeyEvent.VK_DOWN);
        assertEquals(PauseMenu.GIVE_UP_OPTION,
                screen.getPauseMenu().getActiveSelection().getSelectedIndex());

        // Enter Give Up confirmation: Cancel is selected by default.
        tap(screen, KeyEvent.VK_ENTER);
        assertSame(PauseMenu.View.CONFIRM_GIVE_UP, screen.getPauseMenu().getView());
        assertEquals(PauseMenu.CANCEL_GIVE_UP_OPTION,
                screen.getPauseMenu().getActiveSelection().getSelectedIndex());

        // Confirming default (Cancel) returns to Pause Root without ending the run.
        tap(screen, KeyEvent.VK_ENTER);
        assertSame(PauseMenu.View.ROOT, screen.getPauseMenu().getView());
        assertTrue(screen.isPaused());
        assertTrue(screen.isRunning);
        assertFalse(screen.isGivenUp());

        // Re-enter Give Up confirmation and cancel via ESC.
        tap(screen, KeyEvent.VK_ENTER);
        assertSame(PauseMenu.View.CONFIRM_GIVE_UP, screen.getPauseMenu().getView());
        tap(screen, KeyEvent.VK_ESCAPE);
        assertSame(PauseMenu.View.ROOT, screen.getPauseMenu().getView());
        assertTrue(screen.isPaused());

        // Re-enter Give Up confirmation and select Confirm Give Up.
        tap(screen, KeyEvent.VK_ENTER);
        tap(screen, KeyEvent.VK_DOWN);
        assertEquals(PauseMenu.CONFIRM_GIVE_UP_OPTION,
                screen.getPauseMenu().getActiveSelection().getSelectedIndex());
        tap(screen, KeyEvent.VK_ENTER);

        assertTrue(screen.isGivenUp());
        assertFalse(screen.isPaused());
        assertFalse(screen.isStageCleared());
        assertFalse(screen.isRunning);
        assertSame(Destination.TITLE, screen.nextDestination);
        assertEquals(0, screen.getGameState().getScore());
    }

    @Test
    void mouseHoverAndClickNavigatePauseMenuAndSubmenus() throws Exception {
        GameScreen screen = activeCampaignScreen(null);
        tap(screen, KeyEvent.VK_ESCAPE);
        assertTrue(screen.isPaused());

        // Hover and click Settings in Pause Root.
        int settingsY = optionY(screen, PauseMenu.SETTINGS_OPTION, "root");
        input.mouseMoved(mouse(MouseEvent.MOUSE_MOVED, settingsY));
        screen.update();
        assertEquals(PauseMenu.SETTINGS_OPTION,
                screen.getPauseMenu().getActiveSelection().getSelectedIndex());

        input.mousePressed(mouse(MouseEvent.MOUSE_PRESSED, settingsY));
        screen.update();
        input.mouseReleased(mouse(MouseEvent.MOUSE_RELEASED, settingsY));
        screen.update();
        assertSame(PauseMenu.View.SETTINGS, screen.getPauseMenu().getView());

        // Click Back in Pause Settings.
        int backY = optionY(screen, PauseMenu.SETTINGS_BACK_OPTION, "settings");
        input.mouseMoved(mouse(MouseEvent.MOUSE_MOVED, backY));
        screen.update();
        input.mousePressed(mouse(MouseEvent.MOUSE_PRESSED, backY));
        screen.update();
        input.mouseReleased(mouse(MouseEvent.MOUSE_RELEASED, backY));
        screen.update();
        assertSame(PauseMenu.View.ROOT, screen.getPauseMenu().getView());

        // Click Give Up -> Click Cancel -> Click Resume.
        int giveUpY = optionY(screen, PauseMenu.GIVE_UP_OPTION, "root");
        input.mouseMoved(mouse(MouseEvent.MOUSE_MOVED, giveUpY));
        screen.update();
        input.mousePressed(mouse(MouseEvent.MOUSE_PRESSED, giveUpY));
        screen.update();
        input.mouseReleased(mouse(MouseEvent.MOUSE_RELEASED, giveUpY));
        screen.update();
        assertSame(PauseMenu.View.CONFIRM_GIVE_UP, screen.getPauseMenu().getView());

        int cancelY = optionY(screen, PauseMenu.CANCEL_GIVE_UP_OPTION, "confirm");
        input.mouseMoved(mouse(MouseEvent.MOUSE_MOVED, cancelY));
        screen.update();
        input.mousePressed(mouse(MouseEvent.MOUSE_PRESSED, cancelY));
        screen.update();
        input.mouseReleased(mouse(MouseEvent.MOUSE_RELEASED, cancelY));
        screen.update();
        assertSame(PauseMenu.View.ROOT, screen.getPauseMenu().getView());

        int resumeY = optionY(screen, PauseMenu.RESUME_OPTION, "root");
        input.mouseMoved(mouse(MouseEvent.MOUSE_MOVED, resumeY));
        screen.update();
        input.mousePressed(mouse(MouseEvent.MOUSE_PRESSED, resumeY));
        screen.update();
        assertFalse(screen.isPaused());
    }

    @Test
    void pausedTimeFreezesRunSessionCooldownsBuffsSlowAndAnnihilator() throws Exception {
        RunSession session = new RunSession("pause-timing-run");
        GameScreen screen = activeCampaignScreen(session);

        // Advance one active gameplay frame so RunSession starts its active segment.
        screen.update();
        Ship ship = (Ship) readField(screen, "ship");
        PlayerStatus status = screen.getPlayerStatus();
        status.applySlow(ship);
        assertTrue(status.isSlowActive());

        BuffManager buffManager = (BuffManager) readField(screen, "buffManager");
        ItemEffectContext effectContext = (ItemEffectContext) readField(screen, "itemEffectContext");
        assertTrue(buffManager.activate(new Hyperfire(0, 0), effectContext));

        OrbitalAnnihilator annihilator = (OrbitalAnnihilator) readField(screen, "annihilator");
        assertTrue(annihilator.trigger());

        Cooldown testCooldown = Core.getCooldown(200);
        testCooldown.reset();
        testCooldown.shiftBy(500);
        assertFalse(testCooldown.checkFinished());

        // Enter pause and verify RunSession active duration stops accumulating.
        tap(screen, KeyEvent.VK_ESCAPE);
        assertTrue(screen.isPaused());
        long durationAtPause = session.getActiveDurationMillis(System.nanoTime());

        Thread.sleep(60);
        screen.update();
        long durationWhilePaused = session.getActiveDurationMillis(System.nanoTime());
        assertEquals(durationAtPause, durationWhilePaused,
                "Active run duration must stay frozen while paused");

        // Verify BuffManager pause/resume with deterministic clock preserves exact remaining time.
        AtomicLong fakeClock = new AtomicLong(1_000L);
        BuffManager deterministicBuffs = createBuffManagerWithClock(fakeClock);
        assertTrue(deterministicBuffs.activate(new Hyperfire(0, 0), effectContext));
        fakeClock.addAndGet(1_000L);
        deterministicBuffs.pause();
        Long remainingAtPause = deterministicBuffs.getActiveBuffsRemainingTime().get("Hyperfire");
        fakeClock.addAndGet(20_000L);
        assertEquals(remainingAtPause,
                deterministicBuffs.getActiveBuffsRemainingTime().get("Hyperfire"),
                "Remaining buff display must freeze while paused");
        deterministicBuffs.resume();
        deterministicBuffs.update(effectContext);
        assertTrue(ship.isHyperfireEnabled(),
                "Buff must not expire during paused duration");

        // Resume gameplay and confirm active timers were shifted forward cleanly.
        tap(screen, KeyEvent.VK_ESCAPE);
        assertFalse(screen.isPaused());
        assertTrue(status.isSlowActive());
        assertTrue(annihilator.isCharging());
    }

    private GameScreen activeCampaignScreen(final RunSession runSession) {
        GameScreen screen = GameScreenFixtures.gameScreen(
                new GameState(1, 0, 3, 0, 0), new GameSettings(5, 4, 60, 2000),
                false, 448, 520, 60, runSession);
        screen.initialize();
        screen.inputDelay = Core.getCooldown(0);
        screen.isRunning = true;
        return screen;
    }

    private BuffManager createBuffManagerWithClock(final AtomicLong clock) throws Exception {
        java.lang.reflect.Constructor<BuffManager> ctor = BuffManager.class
                .getDeclaredConstructor(java.util.function.LongSupplier.class);
        ctor.setAccessible(true);
        return ctor.newInstance((java.util.function.LongSupplier) clock::get);
    }

    private void tap(final GameScreen screen, final int code) throws Exception {
        if (screen.isPaused()) {
            readyPauseSelection(screen);
        }
        key(code, true);
        screen.update();
        key(code, false);
        if (screen.isRunning) {
            screen.update();
        }
    }

    private void readyPauseSelection(final GameScreen screen) throws Exception {
        MenuSelection selection = screen.getPauseMenu().getActiveSelection();
        Field cooldownField = MenuSelection.class.getDeclaredField("selectionCooldown");
        cooldownField.setAccessible(true);
        Object cooldown = cooldownField.get(selection);
        Field timeField = cooldown.getClass().getDeclaredField("time");
        timeField.setAccessible(true);
        timeField.setLong(cooldown, 0);
    }

    private int optionY(final GameScreen screen, final int option, final String kind) {
        for (int y = 0; y < screen.getHeight(); y++) {
            int hovered;
            if ("root".equals(kind)) {
                hovered = Core.getDrawManager().getPauseMenuOptionAt(
                        screen, screen.getWidth() / 2, y);
            } else if ("settings".equals(kind)) {
                hovered = Core.getDrawManager().getPauseSettingsOptionAt(
                        screen, screen.getWidth() / 2, y);
            } else {
                hovered = Core.getDrawManager().getGiveUpConfirmOptionAt(
                        screen, screen.getWidth() / 2, y);
            }
            if (hovered == option) {
                return y;
            }
        }
        throw new AssertionError("Pause menu option has no hit area: " + kind + " #" + option);
    }

    private int firstUnusedLetter() {
        int code = KeyEvent.VK_A;
        while (ControlsConfig.isKeyAssigned(code)) {
            code++;
        }
        return code;
    }

    private Object readField(final Object target, final String name) throws Exception {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException e) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    private void setField(final Object target, final String name, final Object value)
            throws Exception {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException e) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    private void key(final int code, final boolean pressed) {
        KeyEvent event = new KeyEvent(inputSource,
                pressed ? KeyEvent.KEY_PRESSED : KeyEvent.KEY_RELEASED,
                System.currentTimeMillis(), 0, code, KeyEvent.CHAR_UNDEFINED);
        if (pressed)
            input.keyPressed(event);
        else
            input.keyReleased(event);
    }

    private MouseEvent mouse(final int id, final int y) {
        return new MouseEvent(inputSource, id, System.currentTimeMillis(), 0,
                224, y, 1, false, MouseEvent.BUTTON1);
    }

    private void releaseInput() {
        for (int code = 0; code < 256; code++)
            key(code, false);
        input.mouseReleased(mouse(MouseEvent.MOUSE_RELEASED, -1));
        input.mouseExited(mouse(MouseEvent.MOUSE_EXITED, -1));
        input.clearLastPressedKey();
    }
}
