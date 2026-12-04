package records;

/** A fixed achievement in the single local player profile. */
public enum Achievement {
    FIRST_RUN("first_run", "First Flight", "Complete your first run."),
    FIRST_ENEMY("first_enemy", "First Contact", "Defeat your first enemy."),
    TWENTY_ENEMIES("twenty_enemies", "Ace Pilot", "Defeat 20 enemies in one run."),
    SIXTY_SECONDS("sixty_seconds", "Still Flying", "Survive 60 active seconds in one run."),
    BEAT_HIGH_SCORE("beat_high_score", "Top That", "Beat a previous run's high score."),
    FIRST_CAMPAIGN_CLEAR("first_campaign_clear", "First Campaign Clear", "Clear the Campaign for the first time."),
    STAGE_EIGHT_BOSS("stage_eight_boss", "Final Boss Down", "Defeat the Stage 8 boss for Dreadnought.");

    private final String id;
    private final String name;
    private final String condition;

    Achievement(final String id, final String name, final String condition) {
        this.id = id;
        this.name = name;
        this.condition = condition;
    }

    public String getId() { return this.id; }
    public String getName() { return this.name; }
    public String getCondition() { return this.condition; }

    public static Achievement fromId(final String id) {
        for (Achievement value : values())
            if (value.id.equals(id))
                return value;
        return null;
    }
}
