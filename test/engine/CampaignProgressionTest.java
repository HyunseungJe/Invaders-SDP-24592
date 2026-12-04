package engine;

import java.util.ArrayList;
import java.util.List;

import campaign.CampaignUpgrades;
import entity.ShipType;
import item.ItemSlots;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import records.RunSession;
import screen.GameScreen;

import static org.junit.jupiter.api.Assertions.*;

class CampaignProgressionTest {
    @ParameterizedTest
    @CsvSource({"false, 2, 7", "true, 1, 7", "true, 2, 8", "true, 3, 8"})
    void qualificationUsesPriorCampaignClearAndLivesAfterStageSeven(
            final boolean clearedBeforeRun, final int livesAtStageSevenClear, final int lastStage) {
        List<Integer> played = new ArrayList<>();
        GameState initial = new GameState(1, 0, 4, 0, 0);
        Core.CampaignStageResult result = Core.playCampaignStages(initial, clearedBeforeRun, state -> {
            int stage = state.getLevel();
            played.add(stage);
            assertSame(initial.getItemSlots(), state.getItemSlots());
            if (stage == 8)
                assertEquals(livesAtStageSevenClear, state.getLivesRemaining());
            int lives = stage == 7 ? livesAtStageSevenClear : state.getLivesRemaining();
            return new Core.CampaignStageResult(withLives(state, lives), true);
        });

        assertTrue(result.cleared());
        assertEquals(lastStage, result.state().getLevel());
        assertEquals(lastStage, played.size());
        assertEquals(lastStage == 8, played.contains(8));
    }

    @ParameterizedTest
    @CsvSource({"7", "8"})
    void losingTheFinalBattleReturnsTheFailedStage(final int failedStage) {
        GameState initial = new GameState(7, 0, 2, 0, 0);
        Core.CampaignStageResult result = Core.playCampaignStages(initial, true, state ->
                state.getLevel() == failedStage
                        ? new Core.CampaignStageResult(withLives(state, 0), false)
                        : new Core.CampaignStageResult(state, true));

        assertFalse(result.cleared());
        assertEquals(failedStage, result.state().getLevel());
        assertEquals(0, result.state().getLivesRemaining());
    }

    @Test
    void theLivesConditionIsCheckedAgainOnTheNextRun() {
        GameState initial = new GameState(7, 0, 2, 0, 0);
        Core.CampaignStageResult firstAttempt = Core.playCampaignStages(initial, true, state ->
                new Core.CampaignStageResult(withLives(state, 1), true));
        Core.CampaignStageResult secondAttempt = Core.playCampaignStages(initial, true, state ->
                new Core.CampaignStageResult(state, true));

        assertEquals(7, firstAttempt.state().getLevel());
        assertEquals(8, secondAttempt.state().getLevel());
    }

    @Test
    void theOfficialBossEncounterKeepsTheRunInventoryAndPlayerState() {
        ItemSlots slots = new ItemSlots();
        GameState state = new GameState(8, 300, 2, 20, 5, slots);
        RunSession run = new RunSession("campaign");
        GameScreen screen = Core.createCampaignStage(state, 448, 520, ShipType.STANDARD,
                run, CampaignUpgrades.none());

        GameState bossStage = screen.getGameState();
        assertSame(slots, bossStage.getItemSlots());
        assertEquals(8, bossStage.getLevel());
        assertEquals(2, bossStage.getLivesRemaining());
        assertEquals(300, bossStage.getScore());
        assertEquals(20, bossStage.getBulletsShot());
        assertEquals(5, bossStage.getShipsDestroyed());
    }

    private static GameState withLives(final GameState state, final int lives) {
        return new GameState(state.getLevel(), state.getScore(), lives,
                state.getBulletsShot(), state.getShipsDestroyed(), state.getItemSlots());
    }
}
