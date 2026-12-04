package screen;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.Random;
import campaign.CampaignStageData;
import entity.item.ChameleonHull;
import item.ItemDropper;
import item.ItemManager;
import engine.Cooldown;
import campaign.CampaignUpgrades;
import engine.Core;
import engine.GameSettings;
import engine.GameState;
import engine.GameplayConfig;
import engine.ControlsConfig;
import engine.LevelGameplayAdapter;
import level.LevelDefinition;
import level.WaveDefinition;
import entity.Bullet;
import boss.BossEvent;
import boss.BossEventListener;
import boss.BossManager;
import boss.BossSpawnRequest;
import boss.BossStatus;
import boss.SpecialAttack.TwinCurtain;
import boss.LoggingBossEventListener;
import entity.BonusEnemyManager;
import entity.Boss;
import entity.BossBullet;
import entity.BulletPool;
import entity.BulletType;
import vfx.ParticleSystem;
import entity.EnemyShip;
import entity.EnemyShipFormation;
import entity.Entity;
import entity.FallingObstacle;
import entity.LoggingPlayerStatusListener;
import entity.PlayerStatusListener;
import entity.PlayerStatusEvent;
import entity.PlayerStatus;
import entity.Ship;
import entity.ShipSkin;
import entity.ShipType;
import audio.AudioManager;
import hud.FloatingScoreHud;
import records.RunSession;
import records.RecordsService;
import records.Achievement;
import event.DefeatedEnemyType;
import event.EnemyDefeatedEvent;
import event.GameplayEventListener;
import event.GameplayEventPublisher;
import event.LevelCompletedEvent;
import java.util.Map;
import java.util.IdentityHashMap;
import java.util.UUID;
import entity.OrbitalAnnihilator;
import entity.Grenade;
import entity.GrenadeFragment;
import hud.BuffHud;
import entity.item.ItemEffectContext;
import item.BuffManager;
import item.ItemApplier;
import item.ItemSlots;

/**
 * Implements the game screen, where the action happens.
 * Plays sound effects for gameplay events.
 *
 * @author <a href="mailto:RobertoIA1987@gmail.com">Roberto Izquierdo Amo</a>
 *
 */
public class GameScreen extends Screen {

    /** Milliseconds until the screen accepts user input. */
    private static final int INPUT_DELAY = 6000;
    /** Bonus score for each life remaining at the end of the level. */
    private static final int LIFE_SCORE = 100;
    /** Time from finishing the level to screen change. */
    private static final int SCREEN_CHANGE_INTERVAL = 1500;
    /** Average time between falling obstacle spawns, in milliseconds. */
    private static final int FALLING_OBSTACLE_INTERVAL = 17500;
    /** Spawn interval varies from fifteen to twenty seconds. */
    private static final int FALLING_OBSTACLE_VARIANCE = 2500;
    /** Height of the interface separation line. */
    private static final int SEPARATION_LINE_HEIGHT = 40;
    /** Damage dealt to the boss by one player shot (to confirm with the
     * weapon developer). */
    private static final int BOSS_DAMAGE_PER_SHOT = 50;
    /** Time the boss explosion stays on screen. */
    private static final int BOSS_EXPLOSION_TIME = 500;
    /** Sound played as the warning before a boss special attack. */
    private static final String BOSS_WARNING_SOUND =
            "audio/sfx/item_laser_charge.wav";
    /** Sound played when a boss special attack fires. */
    private static final String BOSS_SPECIAL_SOUND =
            "audio/sfx/item_laser_beam.wav";
    /** Sound played when the boss appears. */
    private static final String BOSS_SPAWN_SOUND =
            "audio/sfx/boss_spawn.wav";
    /** Sound played when the boss enters a new phase. */
    private static final String BOSS_PHASE_SOUND =
            "audio/sfx/boss_phase.wav";
    /** Sound played when the boss fires a normal attack. */
    private static final String BOSS_SHOT_SOUND =
            "audio/sfx/boss_shoot.wav";
    /** Sound played when the boss is defeated. */
    private static final String BOSS_EXPLOSION_SOUND =
            "audio/sfx/boss_explosion.wav";
    /** Stages where a boss appears (agreed with the team, may change). */
    static final int[] BOSS_LEVELS = { 3, 5, 7 };
    public static final int STAGE_EIGHT = 8;
    private static final int STAGE_EIGHT_BOSS_Y = 56;
    /** Fixed altitude (Y) where a grenade explodes if it hits nothing. */
    private static final int GRENADE_DETONATION_Y = 200;

    /** Time the defeated boss stays on screen as an explosion. */
    private Cooldown bossExplosionCooldown;
    /** Boss of the level, its attacks, events and links to other systems.
     * The only source of truth for the boss. */
    private BossManager bossManager;
    private Boss.BossType bossType;
    /** Set of all bullets fired by the boss. */
    private Set<BossBullet> bossBullets;

    private ItemManager itemManager;
    private final ItemSlots itemSlots;
    private ItemApplier itemApplier;
    private ItemDropper itemDropper;
    private BuffManager buffManager;
    private ItemEffectContext itemEffectContext;
    private final Random obstacleRandom = new Random();
    /** Active hazards; a set permits future expansion beyond one obstacle. */
    private Set<FallingObstacle> fallingObstacles;
    /** Time until the next falling hazard appears. */
    private Cooldown fallingObstacleCooldown;

    /** Grenades launched by the player and not exploded yet. */
    private Set<Grenade> grenades;
    /** Fragments of exploded grenades. */
    private Set<GrenadeFragment> fragments;
    /** Previous frame's item key states, so holding a key acts only once. */
    private boolean switchSlotKeyWasDown;
    private boolean useSlotKeyWasDown;

    /** Player ship type selected before the stage started. */
    private ShipType shipType;
    private final CampaignUpgrades campaignUpgrades;
    /** Current game difficulty settings. */
    private GameSettings gameSettings;
    /** Settings of every wave in this stage, in play order. */
    private List<GameSettings> waves;
    /** Original custom grids; null for the unchanged official campaign path. */
    private List<WaveDefinition> customWaves;
    /** Index of the wave currently being played. */
    private int currentWave;
    /** Current difficulty level number. */
    private int level;
    /** Difficulty selected when this stage was started. */
    private int difficulty;
    /** Formation of enemy ships. */
    private EnemyShipFormation enemyShipFormation;
    /** Player's ship. */
    private Ship ship;
    /** Bonus enemy ship that appears sometimes. */
    private BonusEnemyManager bonusEnemyManager;
    /** Time from finishing the level to screen change. */
    private Cooldown screenFinishedCooldown;
    /** Set of all bullets fired by on screen ships. */
    private Set<Bullet> bullets;
    /** Explosion particles. */
    private ParticleSystem particleSystem = new ParticleSystem();
    /** Current score. */
    private int score;
    private final FloatingScoreHud floatingScoreHud = new FloatingScoreHud();
    /** Player lives left. */
    private PlayerStatus playerStatus;
    /** Total bullets shot by the player. */
    private int bulletsShot;
    /** Total ships destroyed by the player. */
    private int shipsDestroyed;
    /** Moment the game starts. */
    private long gameStartTime;
    /** Checks if the stage was cleared. */
    private boolean stageCleared;
    /** Checks if the level is finished. */
    private boolean levelFinished;
    /** Checks if a bonus life is received. */
    private boolean bonusLife;
    /** Orbital Annihilator (Doomsday Laser), whose item drops on level 7. */
    private OrbitalAnnihilator annihilator;
    /** Last countdown number that played a sound. */
    private int lastCountdown = -1;
    private RunSession runSession;
    private RecordsService recordsService;
    private Achievement visibleAchievement;
    private long achievementNoticeUntil;
    private final GameplayEventPublisher recordsEvents = new GameplayEventPublisher();
    private final Map<EnemyShip,String> defeatIds = new IdentityHashMap<EnemyShip,String>();
    /** Separates the enemy type from the random part of a defeat ID. */
    static final String DEFEAT_ID_SEPARATOR = ":";
    /** Flag to track if the urgent low-health BGM is currently playing. */
    private boolean isLowHealthBGM = false;
    /** Pause menu controller used during official Campaign stages. */
    private final PauseMenu pauseMenu = new PauseMenu();
    /** Whether Campaign gameplay is currently paused. */
    private boolean paused;
    /** Whether the player confirmed Give Up from the pause menu. */
    private boolean givenUp;
    /** Wall-clock timestamp in milliseconds when the current pause began. */
    private long pausedAtMillis;
    /** Monotonic timestamp in nanoseconds when the current pause began. */
    private long pausedAtNanos;
    /** Previous frame's Escape key state, so holding Escape toggles only once. */
    private boolean escapeKeyWasDown;
    /** Prevents confirming Resume with the fire key from firing on the first resumed frame. */
    private boolean suppressFireUntilRelease;

    /**
     * Creates a stage with one or more waves.
     *
     * @param gameState current game state
     * @param waves settings for each wave in play order
     * @param bonusLife whether to award a bonus life
     * @param width screen width
     * @param height screen height
     * @param fps screen frame rate
     * @param shipType selected player ship type
     * @param runSession session used to record the run, or null to skip recording
     * @param campaignUpgrades permanent upgrades to apply, or {@link CampaignUpgrades#none()}
     *                         to use base ship stats
     */
    public GameScreen(final GameState gameState, final List<GameSettings> waves,
            final boolean bonusLife, final int width, final int height, final int fps,
            final ShipType shipType, final RunSession runSession,
            final CampaignUpgrades campaignUpgrades) {
        super(width, height, fps);
        if (campaignUpgrades == null) {
            throw new IllegalArgumentException("Campaign upgrades cannot be null.");
        }
        this.campaignUpgrades = campaignUpgrades;

        this.runSession = runSession;
        this.recordsService = Core.getRecordsService();
        this.recordsEvents.subscribe(EnemyDefeatedEvent.class,
                new GameplayEventListener<EnemyDefeatedEvent>() {
            public void onEvent(final EnemyDefeatedEvent event) {
                if (recordsService != null)
                    recordsService.enemyDefeated(event.getRunId(),
                            event.getEventId(), event.getEnemyType());
            }
        });

        if (shipType == null)
            throw new IllegalArgumentException("Ship type cannot be null.");

        this.shipType = shipType;
        this.waves = copyWaves(waves);
        this.currentWave = 0;
        this.gameSettings = this.waves.get(0);
        this.bonusLife = bonusLife;
        this.level = gameState.getLevel();
        if (isBossLevel(this.level))
            this.bossType = bossTypeForLevel(this.level);
        this.difficulty = GameplayConfig.getDifficulty();
        this.score = gameState.getScore();
        this.playerStatus = new PlayerStatus(
                Math.min(gameState.getLivesRemaining(),
                        this.campaignUpgrades.getMaxLives(this.shipType)),
                this.campaignUpgrades.getMaxLives(this.shipType));
        if (this.bonusLife)
            this.playerStatus.gainLife();
        this.bulletsShot = gameState.getBulletsShot();
        this.shipsDestroyed = gameState.getShipsDestroyed();
        this.itemSlots = gameState.getItemSlots();
    }

    /** Validates every wave before allocating a screen or changing active gameplay. */
    public static GameScreen forCustomLevel(final GameState state,
            final LevelDefinition definition, final double difficultyMultiplier,
            final int width, final int height, final int fps) {
        List<GameSettings> settings = LevelGameplayAdapter.prepare(
                definition, width, height, difficultyMultiplier);
        GameScreen screen = new GameScreen(state, settings, false, width, height, fps,
                ShipType.STANDARD, null, CampaignUpgrades.none());
        screen.customWaves = definition.getWaves();
        return screen;
    }

    /** Creates the standalone boss encounter for an eligible Stage 8 run. */
    public static GameScreen forStageEightBoss(final GameState state,
            final int width, final int height, final int fps, final ShipType shipType,
            final RunSession runSession, final CampaignUpgrades campaignUpgrades) {
        if (state.getLevel() != STAGE_EIGHT)
            throw new IllegalArgumentException("Stage 8 requires a Stage 8 game state");
        GameScreen screen = new GameScreen(state, List.of(new GameSettings(0, 0, 60, 2000)),
                false, width, height, fps, shipType, runSession, campaignUpgrades);
        screen.bossType = Boss.BossType.STAGE_EIGHT;
        return screen;
    }

    private EnemyShipFormation createFormation() {
        EnemyShipFormation formation = this.customWaves == null
                ? new EnemyShipFormation(this.gameSettings, this.level)
                : new EnemyShipFormation(this.gameSettings, this.level, this.customWaves.get(this.currentWave));
        formation.attach(this);
        return formation;
    }

    private static ShipSkin resolveEquippedSkin(final ShipType type) {
        try {
            return Core.getShopController().getEquippedSkin(type);
        } catch (IllegalStateException e) {
            return ShipSkin.DEFAULT;
        }
    }

    /**
     * Initializes basic screen properties, and adds necessary elements.
     */
    public final void initialize() {
        super.initialize();

        enemyShipFormation = createFormation();

        this.ship = new Ship(this.width / 2, this.height - 30,
                this.shipType);
        this.campaignUpgrades.initializeShip(this.ship);
        // The hangar colour has to go through setBaseColor: the ship resets
        // its colour to the base one every frame once the damage flash is
        // over, so a plain setColour is wiped back to the default green.
        this.ship.setBaseColor(ShipCustomization.getColor());
        this.ship.setSkin(resolveEquippedSkin(this.shipType));
        this.annihilator = new OrbitalAnnihilator();
        this.buffManager = new BuffManager();
        this.itemEffectContext = new ItemEffectContext(this.ship,
                this.annihilator, this::launchGrenade);
        this.itemApplier = new ItemApplier(this.buffManager, this.itemEffectContext);
        this.itemManager = new ItemManager(this.height, this.itemSlots);
        this.itemDropper = new ItemDropper(this.itemManager, this.level,
                this.shipsDestroyed);

        this.grenades = new HashSet<Grenade>();
        this.fragments = new HashSet<GrenadeFragment>();
        this.switchSlotKeyWasDown = inputManager.isKeyDown(
                ControlsConfig.getKey(ControlsConfig.SWITCH_SLOT));
        this.useSlotKeyWasDown = inputManager.isKeyDown(
                ControlsConfig.getKey(ControlsConfig.USE_ITEM));
        this.paused = false;
        this.givenUp = false;
        this.escapeKeyWasDown = inputManager.isKeyDown(KeyEvent.VK_ESCAPE);
        this.suppressFireUntilRelease = false;

        this.bonusEnemyManager = new BonusEnemyManager();
        this.screenFinishedCooldown = Core.getCooldown(SCREEN_CHANGE_INTERVAL);
        this.bullets = new HashSet<Bullet>();
        this.fallingObstacles = new HashSet<FallingObstacle>();
        this.fallingObstacleCooldown = Core.getVariableCooldown(
                FALLING_OBSTACLE_INTERVAL, FALLING_OBSTACLE_VARIANCE);
        this.fallingObstacleCooldown.reset();

        this.bossBullets = new HashSet<BossBullet>();
        this.bossManager = new BossManager();
        // Logs boss events for debugging.
        this.bossManager.getEventManager().addListener(
                new LoggingBossEventListener());
        // Boss events also go onto the shared gameplay bus, so Sound,
        // Currency and Records can subscribe to BossEvent.class there, and
        // drive the effects, sounds and records handled on this screen.
        this.bossManager.getEventManager().addListener(
                new BossEventListener() {
            public void onBossEvent(final BossEvent event) {
                recordsEvents.publish(event);
                handleBossEvent(event);
            }
        });
        // Same for the player's own status events.
        this.playerStatus.addListener(new LoggingPlayerStatusListener());
        // Forward them onto the shared gameplay bus as well, so a system that
        // already listens there, such as sound effects, does not have to know
        // about PlayerStatus to receive them.
        this.playerStatus.addListener(new PlayerStatusListener() {
            public void onPlayerStatusEvent(final PlayerStatusEvent event) {
                recordsEvents.publish(event);
                handlePlayerStatusSound(event);
            }
        });
        // The boss appears only on boss stages.
        if (this.bossType != null)
            this.bossManager.spawn(new BossSpawnRequest(this.bossType,
                    (this.width - this.bossType.getWidth()) / 2,
                    this.bossType == Boss.BossType.STAGE_EIGHT ? STAGE_EIGHT_BOSS_Y : 78,
                    this.level, 0));
        this.bossExplosionCooldown = Core.getCooldown(BOSS_EXPLOSION_TIME);

        // Special input delay / countdown.
        this.gameStartTime = System.currentTimeMillis();
        this.inputDelay = Core.getCooldown(INPUT_DELAY);
        this.inputDelay.reset();

        if (this.bonusLife) {
            AudioManager.playSFX("audio/sfx/bonus_life.wav");
        }

        // The last life is checked first, so the urgent track also plays on
        // boss stages.
        if (this.playerStatus.getLives() == 1) {
            AudioManager.playBGM("audio/bgm/music_game_urgent.wav");
            this.isLowHealthBGM = true;
        } else if (this.bossType != null) {
            // Boss stages start the boss music right away, so it already plays
            // during the countdown instead of switching when the boss appears.
            AudioManager.playBGM("audio/bgm/music_boss.wav");
            this.isLowHealthBGM = false;
        } else {
            AudioManager.playBGM("audio/bgm/music_game.wav");
            this.isLowHealthBGM = false;
        }
    }

    /**
     * Starts the action.
     *
     * @return Next screen or game mode to open.
     */
    public final Destination run() {
        try { super.run(); }
        finally { if (this.runSession != null) this.runSession.stopActiveSegment(System.nanoTime()); }

        // Life bonus is only awarded when the stage was cleared.
        if (this.stageCleared)
            this.score += LIFE_SCORE * (this.playerStatus.getLives() - 1);
        this.logger.info("Screen cleared with a score of " + this.score);

        return this.nextDestination;
    }

    @Override
    protected boolean shouldUpdateBackground() {
        return !this.paused;
    }

    @Override
    protected boolean usesGlobalMuteKey() {
        return !this.paused || this.pauseMenu.usesGlobalMuteKey();
    }

    /** Advances one frame and draws the resulting stage state. */
    protected final void update() {
        super.update();

        if (this.paused) {
            PauseMenu.Action action = this.pauseMenu.update(
                    this, this.drawManager, this.inputManager);
            if (action == PauseMenu.Action.RESUME) {
                resumeFromPause();
            } else if (action == PauseMenu.Action.GIVE_UP) {
                giveUpCampaign();
            }
            this.escapeKeyWasDown = inputManager.isKeyDown(KeyEvent.VK_ESCAPE);
            draw(true);
            return;
        }

        boolean countdownFinished = this.inputDelay.checkFinished();
        boolean escapeKeyDown = inputManager.isKeyDown(KeyEvent.VK_ESCAPE);
        boolean newEscapePress = escapeKeyDown && !this.escapeKeyWasDown;
        this.escapeKeyWasDown = escapeKeyDown;
        if (newEscapePress && canPause(countdownFinished)) {
            enterPause();
            draw(true);
            return;
        }

        updateAchievementNotice();
        updatePlayerStatus();

        boolean switchSlotKeyDown = inputManager.isKeyDown(
                ControlsConfig.getKey(ControlsConfig.SWITCH_SLOT));
        boolean useSlotKeyDown = inputManager.isKeyDown(
                ControlsConfig.getKey(ControlsConfig.USE_ITEM));
        if (countdownFinished && !this.levelFinished) {
            updateRunTiming();
            handlePlayerInput(switchSlotKeyDown && !this.switchSlotKeyWasDown,
                    useSlotKeyDown && !this.useSlotKeyWasDown);
            updateWorld();
            updateItems();
            resolveCollisions();
        } else {
            manageGrenades(false);
        }
        this.switchSlotKeyWasDown = switchSlotKeyDown;
        this.useSlotKeyWasDown = useSlotKeyDown;

        cleanBullets();
        this.particleSystem.update();
        advanceStageIfReady();
        if (this.levelFinished)
            this.fallingObstacles.clear();

        this.ship.update();
        draw(countdownFinished);

        if (this.levelFinished && this.screenFinishedCooldown.checkFinished())
            this.isRunning = false;
    }

    private boolean canPause(final boolean countdownFinished) {
        return this.customWaves == null && countdownFinished && !this.levelFinished;
    }

    private void enterPause() {
        this.paused = true;
        this.pausedAtMillis = System.currentTimeMillis();
        this.pausedAtNanos = System.nanoTime();
        if (this.runSession != null)
            this.runSession.stopActiveSegment(this.pausedAtNanos);
        this.buffManager.pause();
        this.annihilator.pause();
        this.floatingScoreHud.pause();
        AudioManager.pauseBGM();
        AudioManager.playSFX(MenuSelection.MENU_SELECT_SOUND);
        this.pauseMenu.open(this.inputManager);
    }

    private void resumeFromPause() {
        long deltaMillis = Math.max(0L, System.currentTimeMillis() - this.pausedAtMillis);
        long deltaNanos = Math.max(0L, System.nanoTime() - this.pausedAtNanos);
        this.paused = false;
        shiftPausedTimers(deltaMillis, deltaNanos);
        this.buffManager.resume();
        this.annihilator.resume();
        this.floatingScoreHud.resume();
        AudioManager.resumeBGM();
        this.switchSlotKeyWasDown = inputManager.isKeyDown(
                ControlsConfig.getKey(ControlsConfig.SWITCH_SLOT));
        this.useSlotKeyWasDown = inputManager.isKeyDown(
                ControlsConfig.getKey(ControlsConfig.USE_ITEM));
        this.escapeKeyWasDown = inputManager.isKeyDown(KeyEvent.VK_ESCAPE);
        this.suppressFireUntilRelease = inputManager.isKeyDown(
                ControlsConfig.getKey(ControlsConfig.FIRE));
    }

    private void shiftPausedTimers(final long deltaMillis, final long deltaNanos) {
        if (this.fallingObstacleCooldown != null)
            this.fallingObstacleCooldown.shiftBy(deltaMillis);
        if (this.bossExplosionCooldown != null)
            this.bossExplosionCooldown.shiftBy(deltaMillis);
        if (this.achievementNoticeUntil > 0 && deltaMillis > 0)
            this.achievementNoticeUntil += deltaMillis;
        if (this.playerStatus != null)
            this.playerStatus.shiftTimers(deltaMillis);
        if (this.ship != null)
            this.ship.shiftTimers(deltaMillis, deltaNanos);
        if (this.enemyShipFormation != null)
            this.enemyShipFormation.shiftTimers(deltaMillis);
        if (this.bonusEnemyManager != null)
            this.bonusEnemyManager.shiftTimers(deltaMillis);
        if (this.bossManager != null)
            this.bossManager.shiftTimers(deltaMillis);
        this.particleSystem.shiftTimers(deltaMillis);
    }

    private void giveUpCampaign() {
        this.givenUp = true;
        this.paused = false;
        this.stageCleared = false;
        this.levelFinished = true;
        this.nextDestination = Destination.TITLE;
        this.isRunning = false;
        if (this.runSession != null)
            this.runSession.stopActiveSegment(System.nanoTime());
        AudioManager.stopBGM();
    }

    private void updateAchievementNotice() {
        if (this.recordsService != null) {
            long now = System.currentTimeMillis();
            if (this.visibleAchievement == null || now >= this.achievementNoticeUntil) {
                this.visibleAchievement = this.recordsService.pollNotification();
                if (this.visibleAchievement != null) {
                    AudioManager.playSFX("audio/sfx/achievement_unlock.wav");
                }
                this.achievementNoticeUntil = this.visibleAchievement == null ? 0 : now + 3000;
            }
        }
    }

    private void updatePlayerStatus() {
        this.playerStatus.update();
        // A shield already active at the start of the frame clears slow before movement.
        clearSlowIfEnergyShieldActive();
    }

    private void updateRunTiming() {
        if (this.runSession != null) this.runSession.startActiveSegment(System.nanoTime());
        if (this.runSession != null && this.recordsService != null)
            this.recordsService.activeDuration(this.runSession.getRunId(),
                    this.runSession.getActiveDurationMillis(System.nanoTime()));
    }

    private void updateWorld() {
        if (this.bossType != Boss.BossType.STAGE_EIGHT)
            this.bonusEnemyManager.update(this.width);

        Boss boss = getBossOnScreen();
        if (boss != null) {
            boss.update(1, this.width - 1);
            this.bossManager.update(
                    this.ship.getPositionX() + this.ship.getWidth() / 2,
                    this.ship.getPositionY(), this.bossBullets);
        }

        updateBallMovement();

        this.enemyShipFormation.update();
        this.enemyShipFormation.shoot(this.bullets, this.ship);
    }

    private void updateItems() {
        this.itemDropper.update(this.shipsDestroyed, this.width,
                SEPARATION_LINE_HEIGHT);
        this.itemManager.update();
        this.buffManager.update(this.itemEffectContext);

        if (!this.ship.isDestroyed())
            this.itemManager.checkCollisions(this.ship);

        // A Chameleon Hull expiry can change the bounds after movement.
        clampShipPosition();
        clampBallPositionY();
    }

    private void resolveCollisions() {
        updateFallingObstacles();
        manageCollisions();
        manageGrenades(true);
        manageBallContact();

        if (this.annihilator.isFiring())
            manageAnnihilatorBeam();
    }

    private void handlePlayerInput(final boolean switchSlot, final boolean useSlot) {
        this.annihilator.update();
        if (switchSlot)
            this.itemSlots.selectNext();
        if (this.ship.isDestroyed())
            return;

        if (useSlot) {
            this.itemSlots.useSelected(this.itemApplier);
            clearSlowIfEnergyShieldActive();
        }
        moveShipHorizontally();
        firePlayerWeapon();
        if (!this.annihilator.isCharging())
            this.bulletsShot += this.ship.updateBurst(this.bullets);
    }

    private void moveShipHorizontally() {
        boolean moveRight = inputManager.isKeyDown(
                ControlsConfig.getKey(ControlsConfig.RIGHT));
        boolean moveLeft = inputManager.isKeyDown(
                ControlsConfig.getKey(ControlsConfig.LEFT));

        boolean isRightBorder = this.ship.getPositionX()
                + this.ship.getWidth() + this.ship.getSpeed() > this.width - 1;
        boolean isLeftBorder = this.ship.getPositionX()
                - this.ship.getSpeed() < 1;

        // Chameleon movement can overshoot the base-speed check in either direction.
        if (moveRight && !isRightBorder) {
            this.ship.moveRight();
            clampShipPosition();
        }
        if (moveLeft && !isLeftBorder) {
            this.ship.moveLeft();
            clampShipPosition();
        }
    }

    private void firePlayerWeapon() {
        boolean fireDown = inputManager.isKeyDown(
                ControlsConfig.getKey(ControlsConfig.FIRE));
        if (this.suppressFireUntilRelease) {
            if (fireDown)
                return;
            this.suppressFireUntilRelease = false;
        }
        if (!this.annihilator.isCharging() && fireDown) {
            int fired = this.ship.shoot(this.bullets);
            this.bulletsShot += fired;
            if (fired > 0) {
                AudioManager.playSFX("audio/sfx/player_shoot.wav");
            }
        }
    }

    private boolean launchGrenade() {
        if (!this.ship.launchGrenade(this.grenades, GRENADE_DETONATION_Y))
            return false;
        AudioManager.playSFX("audio/sfx/item_grenade_launch.wav");
        return true;
    }

    /** Progression shared by official and custom stages. */
    void advanceStageIfReady() {
        if (!this.levelFinished) {
            if (!this.playerStatus.isAlive()) {
                this.levelFinished = true;
                this.stageCleared = false;
                AudioManager.playSFX("audio/sfx/game_over.wav");
                this.screenFinishedCooldown.reset();
                this.logger.info("Stage " + this.level + " failed.");
            } else if (this.enemyShipFormation.isEmpty() && isBossCleared()) {
                if (this.currentWave < this.waves.size() - 1) {
                    startNextWave();
                } else {
                    this.levelFinished = true;
                    this.stageCleared = true;
                    AudioManager.playSFX("audio/sfx/level_clear.wav");
                    this.screenFinishedCooldown.reset();
                    this.logger.info("Stage " + this.level + " cleared.");
                    publishLevelCompleted();
                }
            }
        }

        if (this.levelFinished && this.runSession != null)
            this.runSession.stopActiveSegment(System.nanoTime());
    }

    /**
     * Publishes the completion of this campaign stage.
     * Custom levels are not included until their identifiers are agreed.
     */
    private void publishLevelCompleted() {
        if (this.customWaves != null)
            return;
        this.recordsEvents.publish(
                new LevelCompletedEvent(this.level, this.difficulty));
    }

    /**
     * Copies the wave list after checking that it can be played.
     *
     * @param waves
     *            Settings of each wave, in play order.
     * @return A copy of the wave list.
     * @throws IllegalArgumentException
     *             If the list is null or empty, or contains a null wave.
     */
    static List<GameSettings> copyWaves(final List<GameSettings> waves) {
        if (waves == null || waves.isEmpty())
            throw new IllegalArgumentException(
                    "A stage must contain at least one wave.");
        List<GameSettings> copy = new ArrayList<GameSettings>(waves);
        for (int i = 0; i < copy.size(); i++)
            if (copy.get(i) == null)
                throw new IllegalArgumentException(
                        "Wave " + (i + 1) + " must not be null.");
        return copy;
    }

    /**
     * Replaces the empty formation with the next wave's formation.
     */
    private void startNextWave() {
        this.fallingObstacles.clear();
        this.fallingObstacleCooldown.reset();
        this.logger.info("Stage " + this.level + " wave " +
                (this.currentWave + 1) + " cleared.");
        this.currentWave++;
        this.gameSettings = this.waves.get(this.currentWave);
        this.enemyShipFormation = createFormation();
        AudioManager.playSFX("audio/sfx/wave_transition.wav");
        this.logger.info("Stage " + this.level + " wave " + (this.currentWave + 1) +
                " of " + this.waves.size() + " started.");
    }

    /**
     * Draws the elements associated with the screen.
     */
    private void draw(final boolean countdownFinished) {
        drawManager.initDrawing(this);

        if (this.annihilator.isCharging() || this.annihilator.isFiring())
            drawManager.drawOrbitalAnnihilator(
                    this.ship,
                    OrbitalAnnihilator.BEAM_WIDTH,
                    SEPARATION_LINE_HEIGHT,
                    this.annihilator.isFiring(),
                    this.annihilator.getChargeProgress()
            );

        for (FallingObstacle obstacle : this.fallingObstacles)
            drawManager.drawEntity(obstacle, obstacle.getPositionX(),
                    obstacle.getPositionY());

        drawManager.drawEntity(this.ship, this.ship.getPositionX(),
                this.ship.getPositionY());

        if (this.ship.isShieldActive() && !this.ship.isDestroyed()) {
            drawManager.drawShield(this, this.ship);
        }

        EnemyShip bonusShip = this.bonusEnemyManager.getShip();
        if (bonusShip != null)
            drawManager.drawEntity(bonusShip, bonusShip.getPositionX(),
                    bonusShip.getPositionY());

        Boss boss = getBossOnScreen();
        if (boss != null) {
            if (boss.getType() == Boss.BossType.STAGE_EIGHT
                    && this.bossManager.getAttackSystem().isWindingUp()) {
                int centerX = boss.getPositionX() + boss.getWidth() / 2;
                int top = boss.getPositionY() + boss.getHeight();
                drawManager.drawBossCurtainGap(centerX - TwinCurtain.GAP_OFFSET,
                        TwinCurtain.GAP_HALF_WIDTH, top, this.height - 2);
                drawManager.drawBossCurtainGap(centerX + TwinCurtain.GAP_OFFSET,
                        TwinCurtain.GAP_HALF_WIDTH, top, this.height - 2);
            }
            boolean centerExplosion = boss.isDefeated()
                    && boss.getType() == Boss.BossType.STAGE_EIGHT;
            int offsetX = centerExplosion ? boss.getWidth() / 2 - 13 : 0;
            int offsetY = centerExplosion ? boss.getHeight() / 2 - 7 : 0;
            drawManager.drawEntity(boss, boss.getPositionX() + offsetX,
                    boss.getPositionY() + offsetY);
        }

        for (BossBullet bossBullet : this.bossBullets)
            drawManager.drawEntity(bossBullet, bossBullet.getPositionX(),
                    bossBullet.getPositionY());

        enemyShipFormation.draw();

        for (Bullet bullet : this.bullets)
            drawManager.drawEntity(bullet, bullet.getPositionX(),
                    bullet.getPositionY());

        for (Grenade grenade : this.grenades)
            drawManager.drawGrenade(grenade);
        for (GrenadeFragment fragment : this.fragments)
            drawManager.drawGrenadeFragment(fragment);

        this.itemManager.draw(this.drawManager);

        drawManager.drawFloatingScores(floatingScoreHud, this);

        // Interface.
        drawManager.drawScore(this, this.score);
        drawManager.drawLives(this, this.playerStatus.getLives(),
                this.playerStatus.getMaxLives());
        int totalStages = this.bossType == Boss.BossType.STAGE_EIGHT
                ? STAGE_EIGHT : CampaignStageData.getTotalStages();
        drawManager.drawLevel(this, this.level, totalStages);
        drawManager.drawBossHealth(this, this.bossManager.getHudInfo());
        try { // Includes rewards awaiting settlement; read every frame.
            drawManager.drawCredits(this, Core.getAssetHudSnapshot().getCredits());
        } catch (IllegalStateException e) {
            // Assets are not initialized (e.g. screen-only tests): skip credits.
        }

        drawManager.drawItemSlots(this.itemSlots);
        drawManager.drawBuffs(this, BuffHud.buildIndicators(
                this.buffManager.getActiveBuffsRemainingTime()));

        if (this.annihilator.isCharging() || this.annihilator.isFiring())
            drawManager.drawAnnihilatorGauge(
                    this,
                    this.annihilator.getChargeProgress());

        drawManager.drawHorizontalLine(this, SEPARATION_LINE_HEIGHT - 1);

        // Countdown to game start.
        if (!countdownFinished) {
            int countdown = (int) ((INPUT_DELAY
                    - (System.currentTimeMillis()
                    - this.gameStartTime)) / 1000);
            playCountdownSound(countdown);
            drawManager.drawCountDown(this, this.level, countdown,
                    this.bonusLife);
            drawManager.drawHorizontalLine(this, this.height / 2 - this.height
                    / 12);
            drawManager.drawHorizontalLine(this, this.height / 2 + this.height
                    / 12);
        }
        drawManager.drawParticles(this.particleSystem);

        if (this.visibleAchievement != null)
            drawManager.drawAchievementNotice(this, this.visibleAchievement);
        if (this.paused)
            this.pauseMenu.draw(this, this.drawManager);
        drawManager.completeDrawing(this);
    }

    /**
     * Cleans bullets that go off screen.
     */
    private void cleanBullets() {
        Set<Bullet> recyclable = new HashSet<Bullet>();
        for (Bullet bullet : this.bullets) {
            bullet.update();
            // An aimed shot can travel almost horizontally, so a bullet that
            // leaves sideways has to be retired as well. Checking only the Y
            // axis left a bullet with no vertical speed on screen for the
            // rest of the level, drawn and collision-checked every frame and
            // never returned to the pool.
            if (bullet.getPositionY() < SEPARATION_LINE_HEIGHT
                    || bullet.getPositionY() > this.height
                    || bullet.getPositionX() + bullet.getWidth() < 0
                    || bullet.getPositionX() > this.width)
                recyclable.add(bullet);
        }
        this.bullets.removeAll(recyclable);
        BulletPool.recycle(recyclable);

        Set<BossBullet> outside = new HashSet<BossBullet>();
        for (BossBullet bossBullet : this.bossBullets) {
            bossBullet.update();
            if (bossBullet.isOutside(SEPARATION_LINE_HEIGHT, this.width,
                    this.height))
                outside.add(bossBullet);
        }
        this.bossBullets.removeAll(outside);
    }

    /** Advances existing hazards and spawns new ones after collisions. */
    private void updateFallingObstacles() {
        for (Iterator<FallingObstacle> iterator =
                this.fallingObstacles.iterator(); iterator.hasNext();) {
            FallingObstacle obstacle = iterator.next();
            obstacle.update();
            if (obstacle.hasLeftScreen(this.height)) {
                iterator.remove();
                this.fallingObstacleCooldown.reset();
            }
        }
        manageFallingObstacleCollisions();

        // A new obstacle gets one frame at its spawn position before it can hit.
        if (this.fallingObstacles.isEmpty()
                && this.fallingObstacleCooldown.checkFinished()) {
            int rightmostX = this.width - FallingObstacle.WIDTH - 1;
            int positionX = 1 + this.obstacleRandom.nextInt(rightmostX);
            this.fallingObstacles.add(new FallingObstacle(positionX,
                    SEPARATION_LINE_HEIGHT));
        }
    }

    /** Consumes a colliding hazard, applying only the existing slow effect. */
    private void manageFallingObstacleCollisions() {
        for (Iterator<FallingObstacle> iterator =
             this.fallingObstacles.iterator(); iterator.hasNext();) {
            FallingObstacle obstacle = iterator.next();
            if (checkCollision(obstacle, this.ship)) {
                // Remove first so a single obstacle can trigger only one collision.
                iterator.remove();
                this.fallingObstacleCooldown.reset();
                if (!this.ship.isInvulnerable()) {
                    if (this.ship.isShieldActive()) {
                        AudioManager.playSFX("audio/sfx/item_shield_block.wav");
                    } else {
                        AudioManager.playSFX("audio/sfx/obstacle_hit.wav");
                        this.playerStatus.applySlow(this.ship);
                    }
                }
            }
        }
    }

    /** Clears an existing slow as soon as the Energy Shield item is active. */
    private void clearSlowIfEnergyShieldActive() {
        if (this.ship.isShieldActive())
            this.playerStatus.clearSlowDebuff();
    }

    /**
     * Manages collisions between bullets and ships.
     */
    private void manageCollisions() {
        Set<Bullet> recyclable = new HashSet<Bullet>();
        for (Bullet bullet : this.bullets) {
            if (bullet.isEnemyBullet()) {
                if (checkCollision(bullet, this.ship)) {
                    recyclable.add(bullet);
                    damagePlayer(1, "Hit on player ship");
                }
            } else {
                for (EnemyShip enemyShip : this.enemyShipFormation) {
                    if (!enemyShip.isDestroyed()
                            && checkCollision(bullet, enemyShip)) {
                        recyclable.add(bullet);
                        if (this.enemyShipFormation.hit(enemyShip)) {
                            AudioManager.playSFX("audio/sfx/enemy_explosion.wav");
                            handleEnemyDefeat(enemyShip);
                        }
                        break;
                    }
                }

                EnemyShip bonusShip = this.bonusEnemyManager.getShip();
                if (!recyclable.contains(bullet) && this.bonusEnemyManager.isActive()
                        && checkCollision(bullet, bonusShip)) {
                    handleBonusEnemyDefeat(bonusShip);
                    recyclable.add(bullet);
                }

                // A bullet that already hit a ship cannot also hit the boss.
                Boss boss = getBossOnScreen();
                if (boss != null && !boss.isDefeated()
                        && !recyclable.contains(bullet)
                        && checkCollision(bullet, boss)) {
                    damageBoss(getBossDamagePerBullet());
                    recyclable.add(bullet);
                }
            }
        }
        recyclable.addAll(this.itemManager.checkBulletCollisions(
            this.bullets, recyclable));
        this.bullets.removeAll(recyclable);
        BulletPool.recycle(recyclable);

        Set<BossBullet> hitBossBullets = new HashSet<BossBullet>();
        for (BossBullet bossBullet : this.bossBullets) {
            if (checkCollision(bossBullet, this.ship)) {
                hitBossBullets.add(bossBullet);
                damagePlayer(bossBullet.getDamage(),
                        "Hit on player ship by the boss");
            }
        }
        this.bossBullets.removeAll(hitBossBullets);
    }

    /**
     * Handles an enemy already destroyed by the formation. Collision paths play
     * the sound so attacks that hit several enemies can play it once per pass.
     */
    private void handleEnemyDefeat(final EnemyShip enemy) {
        this.score += enemy.getPointValue();
        this.floatingScoreHud.show(enemy);
        this.shipsDestroyed++;
        recordEnemyDefeat(enemy);
        spawnEnemyExplosion(enemy);
        this.itemDropper.onEnemyDestroyed(enemy, this.playerStatus.isAlive(),
                this.shipType, this.enemyShipFormation.isEmpty());
    }

    private void handleBonusEnemyDefeat(final EnemyShip bonusShip) {
        recordEnemyDefeat(bonusShip);
        this.floatingScoreHud.show(bonusShip);
        this.score += this.bonusEnemyManager.destroy();
        this.shipsDestroyed++;
        spawnEnemyExplosion(bonusShip);
        this.itemDropper.onBonusEnemyDestroyed(bonusShip,
                this.playerStatus.isAlive());
    }

    private void spawnEnemyExplosion(final EnemyShip enemy) {
        this.particleSystem.spawnEnemyExplosion(
                enemy.getPositionX() + enemy.getWidth() / 2,
                enemy.getPositionY() + enemy.getHeight() / 2);
    }

    /**
     * Applies the Orbital Annihilator beam: destroys every enemy in the
     * corridor and neutralizes enemy projectiles inside it.
     */
    private void manageAnnihilatorBeam() {
        boolean enemyDestroyed = false;
        for (EnemyShip enemyShip : this.enemyShipFormation) {
            if (!enemyShip.isDestroyed()
                    && OrbitalAnnihilator.hits(this.ship, enemyShip)) {
                this.enemyShipFormation.destroy(enemyShip);
                handleEnemyDefeat(enemyShip);
                enemyDestroyed = true;
            }
        }

        if (enemyDestroyed) {
            AudioManager.playSFX("audio/sfx/enemy_explosion.wav");
        }

        EnemyShip bonusShip = this.bonusEnemyManager.getShip();
        if (this.bonusEnemyManager.isActive()
                && OrbitalAnnihilator.hits(this.ship, bonusShip)) {
            handleBonusEnemyDefeat(bonusShip);
        }

        Set<Bullet> neutralized = new HashSet<Bullet>();

        for (Bullet bullet : this.bullets) {
            if (bullet.isEnemyBullet()
                    && OrbitalAnnihilator.hits(this.ship, bullet)) {
                neutralized.add(bullet);
            }
        }

        this.bullets.removeAll(neutralized);
        BulletPool.recycle(neutralized);
    }

    /**
     * Applies one hit to the player. Every source of damage goes through this
     * method, so that the protections and the effects of a hit cannot differ
     * between an enemy bullet and a boss bullet.
     *
     * <p>The order matters. A protection returns before any life is taken,
     * and the ship is destroyed only once the damage was actually accepted,
     * which also stops several bullets in the same frame from each costing a
     * life: the first accepted hit starts the recovery and the rest are
     * turned away by {@link Ship#isInvulnerable()}.</p>
     *
     * @param damage
     *            Amount of damage the source deals.
     * @param logMessage
     *            Description of the source, for the log line.
     * @return Whether a life was lost.
     */
    // The damage path is accessible to tests in the screen package.
    boolean damagePlayer(final int damage, final String logMessage) {
        // The Chameleon Hull makes the ship immune while it is active.
        if (this.ship.isChameleonHullActive())
            return false;
        // Still inside the recovery period from an earlier hit. This outlasts
        // the time the ship cannot move, so that the player is not killed by
        // the shots that were aimed at them while they were held in place.
        if (this.ship.isInvulnerable())
            return false;
        if (this.ship.isShieldActive()) {
            this.logger.info("Shot absorbed by Energy Shield.");
            AudioManager.playSFX("audio/sfx/item_shield_block.wav");
            // The Energy Shield belongs to Ship, so announce the blocked hit
            // for status listeners as well.
            this.playerStatus.announceDamageBlocked(damage);
            return false;
        }
        if (!this.playerStatus.takeDamage(damage))
            return false;
        AudioManager.playSFX("audio/sfx/player_hit.wav");

        this.ship.destroy();
        this.annihilator.cancelCharge();
        this.ship.triggerDamageFeedback();
        this.particleSystem.spawnPlayerExplosion(
                this.ship.getPositionX() + this.ship.getWidth() / 2,
                this.ship.getPositionY() + this.ship.getHeight() / 2);
        this.buffManager.resetAllBuffs(this.itemEffectContext);
        if (this.playerStatus.getLives() == 1 && !this.isLowHealthBGM) {
            AudioManager.playBGM("audio/bgm/music_game_urgent.wav");
            this.isLowHealthBGM = true;
        }
        this.logger.info(logMessage + ", " + this.playerStatus.getLives()
                + " lives remaining.");
        return true;
    }

    /**
     * Checks if two entities are colliding.
     *
     * @param a
     *            First entity, the bullet.
     * @param b
     *            Second entity, the ship.
     * @return Result of the collision test.
     */
    private boolean checkCollision(final Entity a, final Entity b) {
        // Calculate center point of the entities in both axis.
        int centerAX = a.getPositionX() + a.getWidth() / 2;
        int centerAY = a.getPositionY() + a.getHeight() / 2;
        int centerBX = b.getPositionX() + b.getWidth() / 2;
        int centerBY = b.getPositionY() + b.getHeight() / 2;
        // Calculate maximum distance without collision.
        int maxDistanceX = a.getWidth() / 2 + b.getWidth() / 2;
        int maxDistanceY = a.getHeight() / 2 + b.getHeight() / 2;
        // Calculates distance.
        int distanceX = Math.abs(centerAX - centerBX);
        int distanceY = Math.abs(centerAY - centerBY);

        return distanceX < maxDistanceX && distanceY < maxDistanceY;
    }

    /**
     * Checks if the stage was cleared.
     *
     * @return True if all enemies were defeated with the ship alive.
     */
    /**
     * Applies damage to the boss. Every attack that hurts the boss must go
     * through this method, so that the boss events are sent and the defeat
     * explosion starts.
     *
     * @param damage
     *            Amount of health to remove.
     */
    private void damageBoss(final int damage) {
        Boss boss = this.bossManager.getBoss();
        if (boss == null || boss.isDefeated())
            return;
        boss.takeDamage(damage);
        this.bossManager.sync();
        AudioManager.playSFX("audio/sfx/boss_hit.wav");

        // The check above stops a defeated boss from being hit again, so the
        // score is given only once per boss.
        if (boss.isDefeated()) {
            this.bossExplosionCooldown.reset();
            this.score += boss.getType().getPointValue();
            this.logger.info("Boss " + boss.getType() + " defeated, +"
                    + boss.getType().getPointValue() + " points.");
        }
    }

    /**
     * Returns the damage one player bullet deals to the boss. A RAPID shot
     * fires its bullets one after another on the same line, so they share
     * the damage of one shot. MULTI bullets spread apart and at most one of
     * them can reach the boss, so each keeps the full damage.
     *
     * @return Damage per bullet.
     */
    private int getBossDamagePerBullet() {
        // The current type, which can change during the game.
        if (this.ship.getCurrentBulletType() == BulletType.RAPID)
            return BOSS_DAMAGE_PER_SHOT / BulletType.RAPID.getShotCount();
        return BOSS_DAMAGE_PER_SHOT;
    }

    /**
     * Returns the boss to update and draw. A defeated boss stays on screen
     * until its explosion has been shown.
     *
     * @return Boss on screen, or null.
     */
    private Boss getBossOnScreen() {
        Boss boss = this.bossManager.getBoss();
        if (boss == null)
            return null;
        if (boss.isDefeated() && this.bossExplosionCooldown.checkFinished())
            return null;
        return boss;
    }

    /**
     * Checks whether the stage may end as far as the boss is concerned. The
     * battle state comes from the BossManager, and a defeated boss leaves the
     * screen only after its explosion has been shown.
     *
     * @return True when no boss is holding the stage open.
     */
    private boolean isBossCleared() {
        return this.bossManager.getStatus().getBattleState()
                != BossStatus.BattleState.IN_BATTLE
                && getBossOnScreen() == null;
    }

    /**
     * Picks the boss for a stage. The slow boss opens the run; the faster
     * one, which reaches its stronger phases earlier, takes the later boss
     * stages, so the two differ in more than their health bar.
     *
     * @param level
     *            Stage number, starting at 1.
     * @return Boss to spawn on that stage.
     */
    static Boss.BossType bossTypeForLevel(final int level) {
        return level <= firstBossLevel() ? Boss.BossType.BOSS_A
                : Boss.BossType.BOSS_B;
    }

    /**
     * Returns the earliest boss stage, without relying on BOSS_LEVELS being
     * written in ascending order.
     *
     * @return Smallest stage number in BOSS_LEVELS.
     */
    static int firstBossLevel() {
        int first = Integer.MAX_VALUE;
        for (int bossLevel : BOSS_LEVELS)
            first = Math.min(first, bossLevel);
        return first;
    }

    /**
     * Checks if a boss appears in the given stage.
     *
     * @param level
     *            Stage number, starting at 1.
     * @return True if the stage is a boss stage.
     */
    private static boolean isBossLevel(final int level) {
        for (int bossLevel : BOSS_LEVELS)
            if (bossLevel == level)
                return true;
        return false;
    }

    public final boolean isStageCleared() {
        return this.stageCleared;
    }

    /** Returns whether the campaign stage is currently paused. */
    public final boolean isPaused() {
        return this.paused;
    }

    /** Returns whether the player gave up the campaign run from the pause menu. */
    public final boolean isGivenUp() {
        return this.givenUp;
    }

    PauseMenu getPauseMenu() {
        return this.pauseMenu;
    }

    /**
     * Gives the other systems the player's status, to read lives and shield
     * state and to register a {@link entity.PlayerStatusListener}.
     *
     * @return Player status of the current game.
     */
    public final PlayerStatus getPlayerStatus() {
        return this.playerStatus;
    }

    /**
     * Returns a GameState object representing the status of the game.
     *
     * @return Current game state.
     */
    public final GameState getGameState() {
        return new GameState(this.level, this.score,
                this.playerStatus.getLives(),
                this.bulletsShot, this.shipsDestroyed, this.itemSlots);
    }

    /**
     * Plays the countdown sound once each time the countdown number changes.
     *
     * @param countdown
     *            Number currently shown in the countdown.
     */
    private void playCountdownSound(final int countdown) {
        if (countdown == this.lastCountdown)
            return;
        this.lastCountdown = countdown;
        if (countdown == 0)
            AudioManager.playSFX("audio/sfx/countdown_go.wav");
        else if (countdown <= 3)
            AudioManager.playSFX("audio/sfx/countdown_beep.wav");
    }

    /**
     * Plays the effects and sounds of a boss event and records the boss
     * defeat (PRD 5.3, 5.4).
     *
     * @param event
     *            Boss event.
     */
    private void handleBossEvent(final BossEvent event) {
        switch (event.getType()) {
        case SPAWNED:
            AudioManager.playSFX(BOSS_SPAWN_SOUND);
            break;
        case PHASE_CHANGED:
            AudioManager.playSFX(BOSS_PHASE_SOUND);
            break;
        case ATTACK:
            if (event.isSpecial())
                AudioManager.playSFX(event.isWindup()
                        ? BOSS_WARNING_SOUND : BOSS_SPECIAL_SOUND);
            else
                AudioManager.playSFX(BOSS_SHOT_SOUND);
            break;
        case DEFEATED:
            AudioManager.playSFX(BOSS_EXPLOSION_SOUND);
            // Three explosions across the boss, as it is bigger than an enemy.
            for (int i = -1; i <= 1; i++)
                this.particleSystem.spawnEnemyExplosion(
                        event.getPositionX() + i * event.getBossWidth() / 3,
                        event.getPositionY());
            // The boss manager sends this once per boss, so the count and
            // the record are both taken from here. The score screen and the
            // saved run record read shipsDestroyed, not the defeat events,
            // so a boss went uncounted in both until this.
            this.shipsDestroyed++;
            recordBossDefeat(event.getBossType());
            break;
        default:
            break;
        }
    }

    /**
     * Plays the sound that matches a player slow status event.
     *
     * @param event
     *            Player status event.
     */
    private void handlePlayerStatusSound(final PlayerStatusEvent event) {
        switch (event.getType()) {
            case SLOW_STARTED:
            case SLOW_REFRESHED:
                AudioManager.playSFX("audio/sfx/status_slow_start.wav");
                break;
            case SLOW_ENDED:
                AudioManager.playSFX("audio/sfx/status_slow_end.wav");
                break;
            default:
                break;
        }
    }

    /**
     * Counts the boss as a defeated enemy in the run records. The boss
     * manager sends BossDefeated only once, so one id per boss is enough.
     * The boss type travels on this event too, so a listener needs only one
     * subscription for every kind of defeat.
     *
     * @param bossType
     *            Kind of boss that was defeated.
     */
    private void recordBossDefeat(final Boss.BossType bossType) {
        if (this.runSession == null)
            return;
        DefeatedEnemyType type = classifyBoss(bossType);
        this.recordsEvents.publish(new EnemyDefeatedEvent(
                this.runSession.getRunId(), newDefeatId(type), type));
    }

    /**
     * Builds the ID of one defeat, grouped by the type of enemy defeated. The
     * random part keeps every defeat distinct, so two enemies of the same
     * type still count as two defeats and the ID stays usable on its own for
     * duplicate detection. The type is handed out here rather than derived by
     * a listener; {@link EnemyDefeatedEvent#getEnemyType()} remains the value
     * to read, and this prefix only groups the IDs it accompanies.
     *
     * @param type
     *            Classification of the defeated enemy.
     * @return Defeat ID beginning with its enemy type.
     */
    private static String newDefeatId(final DefeatedEnemyType type) {
        return type.name() + DEFEAT_ID_SEPARATOR + UUID.randomUUID();
    }

    /**
     * Classifies a defeated boss for its defeat event.
     *
     * @param bossType
     *            Kind of boss that was defeated.
     * @return Classification of the boss, UNKNOWN for an unlisted kind.
     */
    private static DefeatedEnemyType classifyBoss(final Boss.BossType bossType) {
        switch (bossType) {
        case BOSS_A:
            return DefeatedEnemyType.BOSS_A;
        case BOSS_B:
            return DefeatedEnemyType.BOSS_B;
        case STAGE_EIGHT:
            return DefeatedEnemyType.BOSS_STAGE_EIGHT;
        default:
            return DefeatedEnemyType.UNKNOWN;
        }
    }

    private void recordEnemyDefeat(final EnemyShip enemy) {
        if (this.runSession == null) return;
        String id = this.defeatIds.get(enemy);
        if (id == null) { id=newDefeatId(enemy.getDefeatedType()); this.defeatIds.put(enemy,id); }
        this.recordsEvents.publish(new EnemyDefeatedEvent(this.runSession.getRunId(),id,
                enemy.getDefeatedType()));
    }

    /**
     * Gives other systems the shared gameplay event bus. Player status events
     * are published here too, so a listener can subscribe with
     * {@code subscribe(PlayerStatusEvent.class, listener)} and read the type
     * from {@link entity.PlayerStatusEvent#getType()}.
     *
     * @return Shared gameplay event publisher.
     */
    public GameplayEventPublisher getGameplayEvents() { return this.recordsEvents; }

    public String getActiveRunId() { return this.runSession == null ? null : this.runSession.getRunId(); }

    /** Keep the extra movement inside the existing playfield borders. */
    private void clampShipPosition() {
        this.ship.setPositionX(clampShipPositionX(this.ship.getPositionX(),
                this.ship.getWidth(), this.width));
    }

    /**
     * Keeps a ship position inside the playfield borders.
     *
     * @param positionX
     *            Position to clamp, on the X axis.
     * @param shipWidth
     *            Width of the ship being moved.
     * @param screenWidth
     *            Width of the playfield.
     * @return Clamped position on the X axis.
     */
    static int clampShipPositionX(final int positionX, final int shipWidth,
            final int screenWidth) {
        final int leftBoundary = 1;
        final int rightBoundary = Math.max(leftBoundary,
                screenWidth - shipWidth - 1);
        return Math.max(leftBoundary, Math.min(positionX, rightBoundary));
    }

    /** Vertical keys are enabled only during the star transformation. */
    private void updateBallMovement() {
        if (!this.ship.isChameleonHullActive() || this.ship.isDestroyed()) {
            return;
        }

        boolean up = inputManager.isKeyDown(KeyEvent.VK_UP)
                || inputManager.isKeyDown(KeyEvent.VK_W);
        boolean down = inputManager.isKeyDown(KeyEvent.VK_DOWN)
                || inputManager.isKeyDown(KeyEvent.VK_S);

        if (up && !down) {
            this.ship.moveUp();
        }
        if (down && !up) {
            this.ship.moveDown();
        }

        clampBallPositionY();
    }

    private void clampBallPositionY() {
        if (this.ship.isChameleonHullActive()) {
            int minimumY = SEPARATION_LINE_HEIGHT + 1;
            int maximumY = this.height - this.ship.getHeight() - 1;

            this.ship.setPositionY(
                    Math.max(
                            minimumY,
                            Math.min(maximumY, this.ship.getPositionY())
                    )
            );
        }
    }

    /** Contact kills use the existing score, destruction and drop systems. */
    private void manageBallContact() {
        if (this.ship.isDestroyed() || !this.ship.isChameleonHullActive()) {
            return;
        }
        boolean enemyDestroyed = false;
        for (EnemyShip enemy : this.enemyShipFormation) {
            if (!enemy.isDestroyed() && checkCollision(this.ship, enemy)) {
                this.enemyShipFormation.destroy(enemy);
                handleEnemyDefeat(enemy);
                enemyDestroyed = true;
            }
        }
        if (enemyDestroyed) {
            AudioManager.playSFX("audio/sfx/enemy_explosion.wav");
        }

        EnemyShip bonusShip = this.bonusEnemyManager.getShip();
        if (this.bonusEnemyManager.isActive()
                && checkCollision(this.ship, bonusShip)) {
            handleBonusEnemyDefeat(bonusShip);
        }
    }

    /**
     * Moves the grenades and their fragments. Once the stage has ended,
     * they keep moving without dealing damage. Pass {@code canHit} only
     * while the stage is in progress.
     */
    private void manageGrenades(final boolean canHit) {
        Set<Grenade> exploded = new HashSet<Grenade>();
        for (Grenade grenade : this.grenades) {
            grenade.update();

            boolean impact = false;
            if (canHit) {
                for (EnemyShip enemyShip : this.enemyShipFormation)
                    if (!enemyShip.isDestroyed()
                            && checkCollision(grenade, enemyShip)) {
                        impact = true;
                        break;
                    }
                if (!impact && this.bonusEnemyManager.isActive()
                        && checkCollision(grenade,
                                this.bonusEnemyManager.getShip()))
                    impact = true;
            }

            if (impact || grenade.hasReachedAltitude()) {
                exploded.add(grenade);
                this.fragments.addAll(GrenadeFragment.explode(
                        grenade.getCenterX(), grenade.getCenterY()));
                AudioManager.playSFX("audio/sfx/item_grenade_explode.wav");
            }
        }
        this.grenades.removeAll(exploded);

        boolean enemyDestroyed = false;
        Set<GrenadeFragment> expired = new HashSet<GrenadeFragment>();
        for (GrenadeFragment fragment : this.fragments) {
            fragment.update();

            boolean used = false;
            if (canHit) {
                for (EnemyShip enemyShip : this.enemyShipFormation)
                    if (!enemyShip.isDestroyed()
                            && checkCollision(fragment, enemyShip)) {
                        this.enemyShipFormation.destroy(enemyShip);
                        handleEnemyDefeat(enemyShip);
                        enemyDestroyed = true;
                        used = true;
                        break;
                    }

                EnemyShip bonusShip = this.bonusEnemyManager.getShip();
                if (!used && this.bonusEnemyManager.isActive()
                        && checkCollision(fragment, bonusShip)) {
                    handleBonusEnemyDefeat(bonusShip);
                    used = true;
                }
            }

            if (used || fragment.isExpired())
                expired.add(fragment);
        }
        this.fragments.removeAll(expired);

        if (enemyDestroyed) {
            AudioManager.playSFX("audio/sfx/enemy_explosion.wav");
        }
    }
}
