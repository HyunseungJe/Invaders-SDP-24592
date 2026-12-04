package records;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class CampaignClearPersistenceTest {
    @TempDir Path directory;

    @Test
    void theFirstClearAchievementUnlocksStageEightAcrossRestarts() {
        Path profile = directory.resolve("profile.properties");
        RecordsService service = new RecordsService(profile);
        try {
            assertTrue(service.completeRun(new RunRecord("first-attempt", 0, 0, 0, 1), false));
            assertFalse(service.hasClearedCampaign());
            assertNotNull(service.getUnlockTime(Achievement.FIRST_RUN));
            assertNull(service.getUnlockTime(Achievement.FIRST_CAMPAIGN_CLEAR));

            service.startRun("first-clear");
            assertTrue(service.completeRun(new RunRecord("first-clear", 100, 1, 0, 2), true));
            assertTrue(service.hasClearedCampaign());
            assertEquals(2L, service.getUnlockTime(Achievement.FIRST_CAMPAIGN_CLEAR));
            assertTrue(service.getCurrentRunUnlocks().contains(Achievement.FIRST_CAMPAIGN_CLEAR));
            assertTrue(service.completeRun(new RunRecord("later-attempt", 0, 0, 0, 3), false));
            service.startRun("repeat-clear");
            assertTrue(service.completeRun(new RunRecord("repeat-clear", 100, 1, 0, 4), true));
            assertEquals(2L, service.getUnlockTime(Achievement.FIRST_CAMPAIGN_CLEAR));
            assertFalse(service.getCurrentRunUnlocks().contains(Achievement.FIRST_CAMPAIGN_CLEAR));
        } finally {
            service.close();
        }
        assertNull(service.getSaveError());

        RecordsService reopened = new RecordsService(profile);
        try {
            assertTrue(reopened.hasClearedCampaign());
            assertEquals(4, reopened.getRecordCount());
            assertEquals(2L, reopened.getUnlockTime(Achievement.FIRST_CAMPAIGN_CLEAR));
        } finally {
            reopened.close();
        }
    }
}
