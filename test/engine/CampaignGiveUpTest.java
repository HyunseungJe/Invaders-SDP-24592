package engine;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import records.Achievement;
import records.RecordsService;
import records.RunSession;
import screen.Destination;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CampaignGiveUpTest {

    @Test
    void giveUpStopsCampaignProgressionImmediately() {
        List<Integer> playedLevels = new ArrayList<>();
        GameState initial = new GameState(1, 0, 3, 0, 0);

        Core.CampaignStageResult result = Core.playCampaignStages(initial, false, state -> {
            playedLevels.add(state.getLevel());
            if (state.getLevel() == 2) {
                return new Core.CampaignStageResult(state, false, true);
            }
            return new Core.CampaignStageResult(state, true);
        });

        assertEquals(List.of(1, 2), playedLevels);
        assertFalse(result.cleared());
        assertTrue(result.givenUp());
        assertEquals(2, result.state().getLevel());
    }

    @Test
    void giveUpAbandonsRunSkipsScoreScreenAndReturnsToTitle(@TempDir final Path tempDir) {
        try (RecordsService records = new RecordsService(tempDir.resolve("records.properties"))) {
            RunSession session = new RunSession("given-up-run");
            records.startRun(session.getRunId());
            session.startActiveSegment(1_000L);
            session.stopActiveSegment(5_000L);

            AtomicBoolean scoreScreenShown = new AtomicBoolean(false);
            Core.CampaignStageResult result = new Core.CampaignStageResult(
                    new GameState(2, 450, 3, 12, 8), false, true);

            Destination destination = Core.finishCampaignRun(result, session, records, ignored -> {
                scoreScreenShown.set(true);
                return Destination.CAMPAIGN;
            });

            assertSame(Destination.TITLE, destination);
            assertFalse(scoreScreenShown.get(),
                    "ScoreScreen must not be shown when the player gives up");
            assertEquals(0, records.getRecordCount(),
                    "Given-up run must not be recorded as a completed run");
            assertEquals(null, records.getUnlockTime(Achievement.FIRST_RUN),
                    "Given-up run must not unlock FIRST_RUN");
        }
    }

    @Test
    void normalRunStillCompletesAndShowsScoreScreen(@TempDir final Path tempDir) {
        try (RecordsService records = new RecordsService(tempDir.resolve("records.properties"))) {
            RunSession session = new RunSession("completed-run");
            records.startRun(session.getRunId());
            session.startActiveSegment(1_000L);
            session.stopActiveSegment(5_000L);

            AtomicBoolean scoreScreenShown = new AtomicBoolean(false);
            Core.CampaignStageResult result = new Core.CampaignStageResult(
                    new GameState(1, 300, 0, 10, 5), false, false);

            Destination destination = Core.finishCampaignRun(result, session, records, ignored -> {
                scoreScreenShown.set(true);
                return Destination.CAMPAIGN;
            });

            assertSame(Destination.CAMPAIGN, destination);
            assertTrue(scoreScreenShown.get());
            assertEquals(1, records.getRecordCount());
            assertTrue(records.getUnlockTime(Achievement.FIRST_RUN) != null);
        }
    }
}
