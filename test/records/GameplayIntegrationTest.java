package records;

import boss.BossManager;
import campaign.CampaignUpgrades;
import engine.*;
import entity.*;
import event.DefeatedEnemyType;
import screen.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;

/** Exercises real collision handlers against the current course gameplay. */
public final class GameplayIntegrationTest {
    private static int checks;
    private static Object get(Object target, String name) throws Exception {
        Field f = field(target.getClass(), name); return f.get(target);
    }
    private static void set(Object target, String name, Object value) throws Exception {
        field(target.getClass(), name).set(target, value);
    }
    private static Field field(Class<?> type, String name) throws Exception {
        while (type != null) {
            try { Field f = type.getDeclaredField(name); f.setAccessible(true); return f; }
            catch (NoSuchFieldException e) { type = type.getSuperclass(); }
        }
        throw new NoSuchFieldException(name);
    }
    private static void call(Object target, String name) throws Exception {
        Method m = target.getClass().getDeclaredMethod(name); m.setAccessible(true); m.invoke(target);
    }
    private static void check(boolean value, String message) {
        checks++; if (!value) throw new AssertionError(message);
    }
    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory(Paths.get("out"), "gameplay-integration-");
        Path profile = directory.resolve("profile.properties");
        Field global = Core.class.getDeclaredField("recordsService"); global.setAccessible(true);
        Object previous = global.get(null);
        RecordsService service = new RecordsService(profile);
        global.set(null, service);
        long firstBossUnlock;
        try {
            for (String path : Arrays.asList("bullet", "beam", "contact")) campaign(service, path);
            menusAndResults();
            firstBossUnlock = stageEightAchievement(service);
            service.startRun("abandoned"); service.abandonRun("abandoned");
            check(!service.enemyDefeated("abandoned", "late", DefeatedEnemyType.A),
                    "abandoned run rejects late events");
            check(service.getRecordCount() == 0, "abandoned run does not create a record");
        } finally { global.set(null, previous); service.close(); }

        RecordsService restored = new RecordsService(profile);
        try {
            check(Objects.equals(firstBossUnlock, restored.getUnlockTime(Achievement.STAGE_EIGHT_BOSS)),
                    "The original Stage 8 unlock is saved across restarts");
            restored.startRun("campaign-after-restart");
            restored.enemyDefeated("campaign-after-restart", "new-defeat", DefeatedEnemyType.BOSS_STAGE_EIGHT);
            check(!restored.getCurrentRunUnlocks().contains(Achievement.STAGE_EIGHT_BOSS),
                    "A repeat defeat after restart does not unlock the achievement again");
        } finally {
            restored.close();
        }
        System.out.println("GameplayIntegrationTest passed: " + checks + " checks.");
    }

    private static long stageEightAchievement(final RecordsService service) throws Exception {
        RunSession regularRun = new RunSession("regular-boss");
        service.startRun(regularRun.getRunId());
        GameScreen regularBoss = GameScreenFixtures.gameScreen(new GameState(7, 0, 2, 0, 0),
                new GameSettings(1, 1, 60, 2000), false, 448, 520, 60, ShipType.STANDARD, regularRun);
        defeatBoss(regularBoss);
        check(service.getUnlockTime(Achievement.STAGE_EIGHT_BOSS) == null,
                "A Stage 7 boss cannot unlock the Stage 8 achievement");

        RunSession first = new RunSession("first-stage-eight");
        service.startRun(first.getRunId());
        defeatBoss(stageEight(first));
        Long unlockTime = service.getUnlockTime(Achievement.STAGE_EIGHT_BOSS);
        check(unlockTime != null && service.getCurrentRunUnlocks().contains(Achievement.STAGE_EIGHT_BOSS),
                "The first Stage 8 defeat is awarded and included in the run results");

        RunSession repeat = new RunSession("repeat-stage-eight");
        service.startRun(repeat.getRunId());
        defeatBoss(stageEight(repeat));
        check(unlockTime.equals(service.getUnlockTime(Achievement.STAGE_EIGHT_BOSS))
                        && !service.getCurrentRunUnlocks().contains(Achievement.STAGE_EIGHT_BOSS),
                "Later Stage 8 defeats keep the original unlock and award nothing again");
        return unlockTime;
    }

    private static GameScreen stageEight(final RunSession run) {
        return GameScreen.forStageEightBoss(new GameState(8, 0, 2, 0, 0), 448, 520, 60,
                ShipType.STANDARD, run, CampaignUpgrades.none());
    }

    private static void defeatBoss(final GameScreen game) throws Exception {
        game.initialize();
        BossManager manager = (BossManager) get(game, "bossManager");
        Method damage = GameScreen.class.getDeclaredMethod("damageBoss", int.class);
        damage.setAccessible(true);
        damage.invoke(game, manager.getBoss().getMaxHealth());
    }
    private static boolean[] keys() throws Exception {
        Field f = InputManager.class.getDeclaredField("keys"); f.setAccessible(true);
        return (boolean[])f.get(null);
    }
    private static void menusAndResults() throws Exception {
        TitleScreen title = new TitleScreen(448,520,60);
        set(title,"inputDelay",Core.getCooldown(0));
        try { call(title,"update"); }
        finally { Arrays.fill(keys(),false); }

        ScoreScreen score = new ScoreScreen(448,520,60,new GameState(1,100,0,1,1),
            Arrays.asList(Achievement.FIRST_ENEMY), 0, false);
        set(score,"inputDelay",Core.getCooldown(0)); set(score,"isNewRecord",false);
        keys()[java.awt.event.KeyEvent.VK_SPACE]=true;
        try { call(score,"update"); }
        finally { Arrays.fill(keys(),false); }
        check(get(score,"nextDestination") == Destination.CAMPAIGN,"results replay starts campaign");
        check(!(Boolean)get(score,"gameCleared"),"failed run is not campaign cleared");
        javax.imageio.ImageIO.write((java.awt.image.BufferedImage)get(Core.getDrawManager(),"backBuffer"),
            "png",Paths.get("out","campaign-results.png").toFile());

        ScoreScreen cleared = new ScoreScreen(448,520,60,
            new GameState(GameScreen.STAGE_EIGHT,500,3,0,20),
            Arrays.asList(Achievement.FIRST_RUN,Achievement.FIRST_ENEMY,Achievement.TWENTY_ENEMIES,
                Achievement.SIXTY_SECONDS,Achievement.BEAT_HIGH_SCORE), 0, true);
        call(cleared,"draw");
        check((Boolean)get(cleared,"gameCleared"),"campaign victory retained with achievement list");
        javax.imageio.ImageIO.write((java.awt.image.BufferedImage)get(Core.getDrawManager(),"backBuffer"),
            "png",Paths.get("out","campaign-cleared-results.png").toFile());

        for (int finalStage : new int[] {7, 8}) {
            ScoreScreen victory = new ScoreScreen(448, 520, 60,
                    new GameState(finalStage, 500, 2, 0, 20), Collections.emptyList(), 0, true);
            check((Boolean) get(victory, "gameCleared")
                    && !(Boolean) get(victory, "stageFailed"),
                    "Clearing stage " + finalStage + " shows a campaign victory");
        }
        ScoreScreen bossDefeat = new ScoreScreen(448, 520, 60,
                new GameState(8, 500, 0, 0, 20), Collections.emptyList(), 0, false);
        check(!(Boolean) get(bossDefeat, "gameCleared") && (Boolean) get(bossDefeat, "stageFailed"),
                "Losing on stage 8 does not show a campaign victory");
    }
    @SuppressWarnings("unchecked")
    private static void campaign(RecordsService service, String path) throws Exception {
        service.startRun(path);
        GameScreen game = GameScreenFixtures.gameScreen(new GameState(7,0,3,0,0),
                new GameSettings(1,1,1000,10000),false,448,520,60,
                // Heavy Tank: the shield-absorption check below needs a ship
                // that can hold the Energy Shield.
                ShipType.TANK,new RunSession(path));
        game.initialize(); set(game,"inputDelay",Core.getCooldown(0));
        Ship player = (Ship)get(game,"ship");
        EnemyShipFormation formation = (EnemyShipFormation)get(game,"enemyShipFormation");
        EnemyShip normal = formation.iterator().next();
        normal.setPositionX(player.getPositionX()); normal.setPositionY(150);
        EnemyShip special = new EnemyShip(); special.setPositionX(player.getPositionX()); special.setPositionY(80);
        set(get(game,"bonusEnemyManager"),"bonusShip",special);
        final List<String> events = new ArrayList<String>();
        game.getGameplayEvents().subscribe(event.EnemyDefeatedEvent.class,
                new event.GameplayEventListener<event.EnemyDefeatedEvent>() {
                    @Override
                    public void onEvent(final event.EnemyDefeatedEvent e) { events.add(e.getEventId()); }
                });
        player.setShieldActive(true);
        Set<Bullet> incoming = (Set<Bullet>)get(game,"bullets");
        incoming.add(BulletPool.getBullet(player.getPositionX()+4,player.getPositionY()+4,4));
        call(game,"manageCollisions");
        check(events.isEmpty() && game.getGameState().getLivesRemaining()==3,
                path+" shield absorption is not an enemy defeat");
        player.setShieldActive(false);
        if (path.equals("bullet")) {
            Set<Bullet> bullets = (Set<Bullet>)get(game,"bullets");
            bullets.add(BulletPool.getBullet(normal.getPositionX()+4,normal.getPositionY()+4,-4));
            bullets.add(BulletPool.getBullet(special.getPositionX()+4,special.getPositionY()+4,-4));
            call(game,"manageCollisions"); call(game,"manageCollisions");
        } else if (path.equals("beam")) {
            call(game,"manageAnnihilatorBeam"); call(game,"manageAnnihilatorBeam");
        } else {
            player.activateChameleonHull();
            normal.setPositionX(player.getPositionX()); normal.setPositionY(player.getPositionY());
            special.setPositionX(player.getPositionX()); special.setPositionY(player.getPositionY());
            call(game,"manageBallContact"); call(game,"manageBallContact");
        }
        check(events.size()==2, path+" reports exactly two enemy defeats");
        check(new HashSet<String>(events).size()==2, path+" supplies distinct event IDs");
        check(game.getGameState().getShipsDestroyed()==2, path+" preserves upstream kill totals");
        set(game,"levelFinished",true);
        EnemyShip lateTarget = new EnemyShip();
        lateTarget.setPositionX(player.getPositionX());
        lateTarget.setPositionY(80);
        set(get(game,"bonusEnemyManager"),"bonusShip",lateTarget);
        incoming.add(BulletPool.getBullet(lateTarget.getPositionX()+4,lateTarget.getPositionY()+4,-4));
        call(game,"update");
        check(events.size()==2,path+" does not count kills after the stage ends");
    }
}
