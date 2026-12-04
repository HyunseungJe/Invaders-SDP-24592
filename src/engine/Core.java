package engine;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.logging.ConsoleHandler;
import java.util.logging.FileHandler;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

import javax.swing.JOptionPane;

import screen.ShopScreen;
import screen.HangarScreen;
import screen.HangarMenuScreen;
import screen.GameModeScreen;
import screen.LoadoutScreen;

import currency.PlayerAssets;
import currency.PlayerAssetsState;
import hud.AssetHudSnapshot;
import item.ConsumableType;
import item.ItemSlots;
import java.util.UUID;
import records.RunSession;
import records.RunRecord;
import records.RunRecordFormatter;
import records.RecordsService;
import level.LevelDefinition;
import audio.AudioControls;
import screen.AudioControlScreen;
import screen.GameScreen;
import screen.HighScoreScreen;
import screen.ScoreScreen;
import screen.Screen;
import screen.Destination;
import screen.TitleScreen;
import entity.ShipSkin;
import entity.ShipType;
import screen.ShipSelectionScreen;
import screen.PlayerRecordsScreen;
import campaign.CampaignStageData;
import campaign.CampaignManager;
import campaign.CampaignUpgrades;
import screen.SettingsScreen;
import screen.ControlsSettingsScreen;
import screen.GameplaySettingsScreen;
import shop.ShopController;
import shop.ShopProducts;

/**
 * Implements core game logic.
 *
 * @author <a href="mailto:RobertoIA1987@gmail.com">Roberto Izquierdo Amo</a>
 *
 */
public final class Core {
    /** Width of current screen. */
    private static final int WIDTH = 448;
    /** Height of current screen. */
    private static final int HEIGHT = 520;
    /** Max fps of current screen. */
    private static final int FPS = 60;

    /** Max lives. */
    private static final int MAX_LIVES = 3;
    /** Levels between extra life. */
    private static final int EXTRA_LIFE_FRECUENCY = 3;

    /** Frame to draw screens on. */
    private static Frame frame;
    /** Screen currently shown. */
    private static Screen currentScreen;
    /** Player assets shared across levels and new games in this session. */
    private static PlayerAssets playerAssets;
    /** Shop controller shared for this application session. */
    private static ShopController shopController;
    /** Rewards shared by Campaign stages and the HUD for this session. */
    private static CampaignRewards campaignRewards;
    private static RecordsService recordsService;
    /** Application logger. */
    private static final Logger LOGGER = Logger.getLogger(Core.class
            .getSimpleName());
    /** Logger handler for printing to disk. */
    private static Handler fileHandler;
    /** Logger handler for printing to console. */
    private static ConsoleHandler consoleHandler;

    /**
     * Test implementation.
     *
     * @param args
     *             Program args, ignored.
     */
    public static void main(final String[] args) {
        run();
    }

    /** Starts the game. */
    public static void run() {
        try {
            LOGGER.setUseParentHandlers(false);

            fileHandler = new FileHandler("log");
            fileHandler.setFormatter(new MinimalFormatter());

            consoleHandler = new ConsoleHandler();
            consoleHandler.setFormatter(new MinimalFormatter());

            LOGGER.addHandler(fileHandler);
            LOGGER.addHandler(consoleHandler);
            LOGGER.setLevel(Level.ALL);

        } catch (Exception e) {
            // TODO handle exception
            e.printStackTrace();
        }
        AudioControls.applySettings();

        frame = new Frame(WIDTH, HEIGHT);
        DrawManager.getInstance().setFrame(frame);
        int width = frame.getWidth();
        int height = frame.getHeight();

        playerAssets = new PlayerAssets();

        if (!initializeShopWithRetry()) {
            frame.dispose();
            if (fileHandler != null) {
                fileHandler.close();
            }
            return;
        }

        campaignRewards = new CampaignRewards(playerAssets, getFileManager());

        recordsService = initializeRecords(Path.of(System.getProperty("user.home"),
                ".space-invaders", "records-achievements.properties"), shopController);
        registerRecordsShutdownHook(recordsService);
        if (recordsService.getSaveError() != null)
            LOGGER.warning(recordsService.getSaveError());
        if (recordsService.getLoadWarning() != null)
            LOGGER.warning(recordsService.getLoadWarning());

        ShipType selectedShip = ShipType.STANDARD;

        Destination nextDestination = Destination.TITLE;
        do {
            switch (nextDestination) {
            case TITLE:
                // Main menu.
                currentScreen = new TitleScreen(width, height, FPS);
                LOGGER.info("Starting " + WIDTH + "x" + HEIGHT
                        + " title screen at " + FPS + " fps.");
                nextDestination = frame.setScreen(currentScreen);
                LOGGER.info("Closing title screen.");
                break;
            case GAME_MODE:
                currentScreen = new GameModeScreen(width, height, FPS);
                LOGGER.info("Starting game mode selection screen.");
                nextDestination = frame.setScreen(currentScreen);
                LOGGER.info("Closing game mode selection screen.");
                break;
            case CAMPAIGN:
                LoadoutScreen loadout = new LoadoutScreen(width, height, FPS,
                        shopController.getProducts(), shopController.snapshot().getItemQuantities());
                currentScreen = loadout;
                nextDestination = frame.setScreen(loadout);
                if (nextDestination == Destination.CAMPAIGN) {
                    nextDestination = playCampaign(selectedShip, width, height, loadout.getSelectedItem());
                }
                break;
            case HIGH_SCORES:
                // High scores.
                currentScreen = new HighScoreScreen(width, height, FPS);
                LOGGER.info("Starting " + WIDTH + "x" + HEIGHT
                        + " high score screen at " + FPS + " fps.");
                nextDestination = frame.setScreen(currentScreen);
                LOGGER.info("Closing high score screen.");
                break;
            case PLAYER_RECORDS:
                currentScreen = new PlayerRecordsScreen(width, height, FPS, recordsService);
                nextDestination = frame.setScreen(currentScreen);
                break;
            case SHOP:
                // Shop.
                currentScreen = new ShopScreen(width, height, FPS, shopController);
                nextDestination = frame.setScreen(currentScreen);
                resolveAssetSaves(false);
                break;
            case HANGAR_MENU:
                currentScreen = new HangarMenuScreen(width, height, FPS);
                nextDestination = frame.setScreen(currentScreen);
                break;
            case SHIP_SELECTION:
                selectedShip = chooseShip(selectedShip, width, height);
                nextDestination = Destination.HANGAR_MENU;
                break;
            case SHIP_CUSTOMIZATION:
                currentScreen = new HangarScreen(width, height, FPS, selectedShip, shopController);
                nextDestination = frame.setScreen(currentScreen);
                resolveAssetSaves(false);
                break;
            case SETTINGS:
                currentScreen = new SettingsScreen(width, height, FPS);
                nextDestination = frame.setScreen(currentScreen);
                break;
            case AUDIO_SETTINGS:
                currentScreen = new AudioControlScreen(width, height, FPS);
                nextDestination = frame.setScreen(currentScreen);
                break;
            case CONTROLS_SETTINGS:
                currentScreen = new ControlsSettingsScreen(width, height, FPS);
                nextDestination = frame.setScreen(currentScreen);
                break;
            case GAMEPLAY_SETTINGS:
                currentScreen = new GameplaySettingsScreen(width, height, FPS);
                nextDestination = frame.setScreen(currentScreen);
                break;
            }

            if (nextDestination == Destination.EXIT && !resolveAssetSaves(true)) {
                nextDestination = Destination.TITLE;
            }
        } while (nextDestination != Destination.EXIT);

        recordsService.close();
        if (recordsService.getSaveError() != null)
            LOGGER.warning(recordsService.getSaveError());
        fileHandler.flush();
        fileHandler.close();
        System.exit(0);
    }

    /** Runs the campaign and returns the destination chosen on its score screen. */
    private static Destination playCampaign(final ShipType selectedShip, final int width, final int height,
            final ConsumableType preparedItem) {
        // The selected ship decides how many lives the run starts with.
        LOGGER.info("Selected ship: " + selectedShip.getName());

        CampaignUpgrades campaignUpgrades = CampaignUpgrades.from(playerAssets.snapshot());
        ItemSlots slots = preparedItem == null ? new ItemSlots()
                : new ItemSlots(preparedItem.createItem(), () -> shopController.consumeItem(preparedItem.getId()));
        GameState initialState = new GameState(1, 0, campaignUpgrades.getMaxLives(selectedShip),
                0, 0, slots);

        // Game & score.
        boolean clearedBeforeRun = recordsService.hasClearedCampaign();
        RunSession runSession = new RunSession(UUID.randomUUID().toString());
        campaignRewards.startRun(runSession.getRunId());
        recordsService.startRun(runSession.getRunId());
        CampaignStageResult result = playCampaignStages(initialState, clearedBeforeRun, state -> {
            GameScreen stage = createCampaignStage(state, width, height, selectedShip,
                    runSession, campaignUpgrades);
            currentScreen = stage;
            LOGGER.info("Starting " + WIDTH + "x" + HEIGHT
                    + " game screen at " + FPS + " fps.");
            runCampaignStage(stage, campaignRewards, screen -> frame.setScreen(screen));
            LOGGER.info("Closing game screen.");
            resolveAssetSaves(false);
            return new CampaignStageResult(stage.getGameState(), stage.isStageCleared(),
                    stage.isGivenUp());
        });

        return finishCampaignRun(result, runSession, recordsService, stageResult -> {
            GameState gameState = stageResult.state();
            LOGGER.info("Starting " + WIDTH + "x" + HEIGHT
                    + " score screen at " + FPS + " fps, with a score of "
                    + gameState.getScore() + ", "
                    + gameState.getLivesRemaining() + " lives remaining, "
                    + gameState.getBulletsShot() + " bullets shot and "
                    + gameState.getShipsDestroyed() + " ships destroyed.");
            long creditsEarned = campaignRewards.getRunCreditsEarned();
            LOGGER.info("Credits earned in this run: " + creditsEarned);
            currentScreen = new ScoreScreen(width, height, FPS, gameState,
                    recordsService.getCurrentRunUnlocks(), creditsEarned, stageResult.cleared());
            Destination nextDestination = frame.setScreen(currentScreen);
            LOGGER.info("Closing score screen.");
            return nextDestination;
        });
    }

    /** Finishes a campaign run, or returns directly to Title when the player gave up. */
    static Destination finishCampaignRun(final CampaignStageResult result,
            final RunSession runSession, final RecordsService service,
            final Function<CampaignStageResult, Destination> showScoreScreen) {
        if (result.givenUp()) {
            if (service != null)
                service.abandonRun(runSession.getRunId());
            LOGGER.info("Campaign run given up by player. Returning to main menu.");
            return Destination.TITLE;
        }

        GameState gameState = result.state();
        RunRecord completedRun = runSession.finish(gameState.getScore(),
                gameState.getShipsDestroyed(), System.currentTimeMillis());
        if (service != null && service.completeRun(completedRun, result.cleared()))
            LOGGER.info("Completed run recorded:\n" + RunRecordFormatter.format(completedRun));

        return showScoreScreen.apply(result);
    }

    static GameScreen createCampaignStage(final GameState state, final int width, final int height,
            final ShipType ship, final RunSession runSession, final CampaignUpgrades upgrades) {
        if (state.getLevel() == GameScreen.STAGE_EIGHT)
            return GameScreen.forStageEightBoss(state, width, height, FPS, ship, runSession, upgrades);

        boolean bonusLife = state.getLevel() % EXTRA_LIFE_FRECUENCY == 0
                && state.getLivesRemaining() < upgrades.getMaxLives(ship);
        return new GameScreen(state,
                Collections.singletonList(applyDifficulty(CampaignStageData.getStageSettings(state.getLevel()))),
                bonusLife, width, height, FPS, ship, runSession, upgrades);
    }

    record CampaignStageResult(GameState state, boolean cleared, boolean givenUp) {
        CampaignStageResult(final GameState state, final boolean cleared) {
            this(state, cleared, false);
        }
    }

    /** Plays until a stage fails, is given up, or the last stage available on this run is cleared. */
    static CampaignStageResult playCampaignStages(final GameState initialState,
            final boolean clearedBeforeRun, final Function<GameState, CampaignStageResult> playStage) {
        GameState state = initialState;
        int lastRegularStage = CampaignStageData.getTotalStages();
        while (true) {
            CampaignStageResult result = playStage.apply(state);
            GameState finishedStage = result.state();
            int level = finishedStage.getLevel();
            if (result.givenUp()) {
                LOGGER.info("Stage " + level + " given up. Ending campaign run.");
                return result;
            }
            if (!result.cleared()) {
                LOGGER.info("Stage " + level + " failed. Not advancing.");
                return result;
            }

            boolean bonusStageAvailable = level == lastRegularStage
                    && clearedBeforeRun && finishedStage.getLivesRemaining() >= 2;
            if (level >= lastRegularStage && !bonusStageAvailable)
                return result;

            state = finishedStage.nextLevel();
            CampaignManager.updateMaxCampaignStage(state.getLevel());
            LOGGER.info("Highest Stage is: " + CampaignManager.getMaxCampaignStage());
        }
    }

    /** Returns the chosen ship, or the current ship when selection is cancelled. */
    private static ShipType chooseShip(final ShipType current, final int width, final int height) {
        ShipSelectionScreen shipSelection = new ShipSelectionScreen(width, height, FPS);
        currentScreen = shipSelection;
        frame.setScreen(currentScreen);

        if (shipSelection.wasSelectionConfirmed()) {
            return shipSelection.getSelectedShip();
        }

        return current;
    }

    /** Registers rewards only for the official Campaign and releases the stage listener on exit. */
    static void runCampaignStage(final GameScreen screen, final CampaignRewards rewards,
            final Consumer<GameScreen> runner) {
        Objects.requireNonNull(runner, "runner");
        try (CampaignRewards.StageSubscription subscription = rewards.subscribe(
                screen.getGameplayEvents(), screen.getGameState().getLevel())) {
            runner.accept(screen);
        }
    }

    private static boolean resolveAssetSaves(final boolean exiting) {
        while (true) {
            SettlementResult result = campaignRewards.retryPendingRewards();
            boolean assetsSaved = shopController.retrySave();
            if (result == SettlementResult.SUCCESS && assetsSaved) return true;

            String message = result == SettlementResult.SETTLEMENT_FAILED
                ? "Your balance is full. Earned Credits remain pending in this session.\n"
                + "Spend Credits in the Shop to make room."
                : "Your latest progress is available in this session, but could not be saved.";
            if (result == SettlementResult.SETTLEMENT_FAILED && !assetsSaved) {
                message += "\nOther changes to your Credits or inventory could not be saved.";
            }
            if (exiting) message += "\nExiting now will lose unsaved progress or pending Credits.";
            String[] options = exiting
                ? new String[] { "Retry", "Return to menu", "Exit without saving" }
                : new String[] { "Retry", "Continue" };
            int choice = JOptionPane.showOptionDialog(frame, message,
                "Unable to save progress", JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE, null, options, "Retry");
            if (choice != 0) return !exiting || choice == 2;
        }
    }

    /** Loads shared assets before creating the session's shop controller. */
    static ShopController initializeShop(final PlayerAssets assets,
            final FileManager files) throws IOException {
        return initializeShop(assets, files, files.loadPlayerAssets());
    }

    static ShopController initializeShop(final PlayerAssets assets,
            final FileManager files, final PlayerAssetsState savedAssets) throws IOException {
        if (!assets.restore(savedAssets)) {
            throw new IOException("Loaded assets could not be restored.");
        }
        return new ShopController(assets, ShopProducts.availableProducts(), files::savePlayerAssets);
    }

    private static boolean initializeShopWithRetry() {
        while (true) {
            try {
                shopController = initializeShop(playerAssets, getFileManager(),
                        getFileManager().loadPlayerAssets());
                return true;
            } catch (IOException exception) {
                LOGGER.warning("Player assets could not be loaded: " + exception);
            } catch (SecurityException exception) {
                LOGGER.warning("Player assets access denied: " + exception);
            }
            int choice = JOptionPane.showOptionDialog(frame,
                    "Your saved progress could not be loaded.\n"
                            + "Your save has not been changed. Retry or quit?",
                    "Unable to load progress", JOptionPane.DEFAULT_OPTION,
                    JOptionPane.WARNING_MESSAGE, null,
                    new String[] { "Retry", "Quit" }, "Retry");
            if (choice != 0) {
                return false;
            }
        }
    }

    /**
     * Runs one validated custom stage in the existing window and returns its result.
     * Call on the game's screen-running thread after file selection/import completes.
     * This path never enters the official campaign loop, unlocks stages, or submits
     * a high score. The caller decides which menu/result screen to display next.
     */
    public static GameState playCustomLevel(final LevelDefinition definition) {
        if (frame == null)
            throw new IllegalStateException("The game window must be initialized first");
        return runCustomLevel(definition, GameplayConfig.getMultiplier(),
                frame.getWidth(), frame.getHeight(), FPS, screen -> {
                    currentScreen = screen;
                    frame.setScreen(screen);
                });
    }

    /** Creates the menu/controller's persistent custom-level selection for this window. */
    public static CustomLevelSession createCustomLevelSession() {
        if (frame == null)
            throw new IllegalStateException("The game window must be initialized first");
        return new CustomLevelSession(frame.getWidth(), frame.getHeight());
    }

    // Runner is separated so handoff and unlock isolation can be checked headlessly.
    static GameState runCustomLevel(final LevelDefinition definition, final double multiplier,
            final int width, final int height, final int fps, final Consumer<GameScreen> runner) {
        Objects.requireNonNull(runner, "runner");
        GameScreen custom = GameScreen.forCustomLevel(
                new GameState(1, 0, MAX_LIVES, 0, 0), definition, multiplier, width, height, fps);
        runner.accept(custom);
        return custom.getGameState();
    }

    private static GameSettings applyDifficulty(
            final GameSettings stageSettings) {
        return applyDifficulty(stageSettings, GameplayConfig.getMultiplier());
    }

    // The calculation is accessible to tests in the engine package.
    static GameSettings applyDifficulty(
            final GameSettings stageSettings, final double multiplier) {
        int movementInterval = Math.max(1,
                (int) Math.round(stageSettings.getBaseSpeed() * multiplier));
        int shootingInterval = Math.max(250,
                (int) Math.round(
                        stageSettings.getShootingFrecuency() * multiplier));

        return new GameSettings(stageSettings.getFormationWidth(),
                stageSettings.getFormationHeight(), movementInterval,
                shootingInterval, stageSettings.getInitialX(),
                stageSettings.getInitialY());
    }

    /**
     * Constructor, not called.
     */
    private Core() {

    }

    /**
     * Controls access to the logger.
     *
     * @return Application logger.
     */
    public static Logger getLogger() {
        return LOGGER;
    }

    /**
     * Controls access to the drawing manager.
     *
     * @return Application draw manager.
     */
    public static DrawManager getDrawManager() {
        return DrawManager.getInstance();
    }

    /**
     * Controls access to the input manager.
     *
     * @return Application input manager.
     */
    public static InputManager getInputManager() {
        return InputManager.getInstance();
    }

    /**
     * Controls access to the file manager.
     *
     * @return Application file manager.
     */
    public static FileManager getFileManager() {
        return FileManager.getInstance();
    }

    /**
     * Returns the initialized session controller without creating or reloading assets.
     *
     * @return The existing shop controller for this application session.
     * @throws IllegalStateException if startup has not initialized the shop controller
     */
    public static ShopController getShopController() {
        if (shopController == null) {
            throw new IllegalStateException("Player assets have not been initialized.");
        }
        return shopController;
    }

    /**
     * Returns balance plus pending rewards on the gameplay thread after startup.
     * Reads the existing session without loading, saving or settling rewards.
     *
     * @throws IllegalStateException if startup has not initialized assets and rewards
     */
    public static AssetHudSnapshot getAssetHudSnapshot() {
        ShopController shop = getShopController();
        if (campaignRewards == null) {
            throw new IllegalStateException("Campaign rewards have not been initialized.");
        }
        long pending = campaignRewards.getPendingCurrency();
        return new AssetHudSnapshot((long) shop.getBalance() + pending);
    }

    /**
     * Controls creation of new cooldowns.
     *
     * @param milliseconds
     *                     Duration of the cooldown.
     * @return A new cooldown.
     */
    public static Cooldown getCooldown(final int milliseconds) {
        return new Cooldown(milliseconds);
    }

    /**
     * Controls creation of new cooldowns with variance.
     *
     * @param milliseconds
     *                     Duration of the cooldown.
     * @param variance
     *                     Variation in the cooldown duration.
     * @return A new cooldown with variance.
     */
    public static Cooldown getVariableCooldown(final int milliseconds,
            final int variance) {
        return new Cooldown(milliseconds, variance);
    }

    static RecordsService initializeRecords(final Path profile, final ShopController shop) {
        return new RecordsService(profile, () -> shop.grantUnlock(ShipSkin.DREADNOUGHT.getId()));
    }

    public static RecordsService getRecordsService() {
        return recordsService;
    }

    private static void registerRecordsShutdownHook(final RecordsService service) {
        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            public void run() {
                service.close();
                if (service.getSaveError() != null)
                    LOGGER.warning(service.getSaveError());
            }
        }, "records-profile-shutdown"));
    }
}
