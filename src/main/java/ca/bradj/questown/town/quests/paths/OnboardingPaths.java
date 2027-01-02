package ca.bradj.questown.town.quests.paths;

public final class OnboardingPaths {

    public static final String ID = "questown:onboarding";

    /** The ids of onboarding.json's batches, as tests and tags name them. */
    public static final String CAMPFIRE_BATCH = "campfire";
    public static final String GATE_BATCH = "gate";
    public static final String EMPTY_ROOM_BATCH = "empty_room";
    public static final String BASICS_BATCH = "basics";
    public static final String FIRST_WORK_REQUEST_BATCH = "first_work_request";
    public static final String HUNTER_GATHERER_BATCH = "hunter_gatherer";
    public static final String BEDROOM_BATCH = "bedroom";
    public static final String COOK_BATCH = "cook";
    public static final String COOK_FOLLOW_UP_BATCH = "cook_follow_up";
    public static final String MINER_BATCH = "miner";

    private OnboardingPaths() {
    }

    /**
     * The tag an onboarding beat's quests carry, {@code <id>/<batch id>},
     * whoever posts the beat: it names the file's batch for that beat.
     */
    public static String batchTag(String batchId) {
        return QuestPath.tag(ID, batchId);
    }
}
