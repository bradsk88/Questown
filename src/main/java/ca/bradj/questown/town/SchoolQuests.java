package ca.bradj.questown.town;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.PickableRoots;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.Quest;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.UUID;

/**
 * Onboarding's school step: a profession the change-profession screen
 * doesn't offer is learned at a school, so its job change asks for one.
 */
public final class SchoolQuests {

    private static final String SCHOOL_FLAVOR =
            "New professions are learned at a school. "
                    + "Build a room with a lectern and a seating marker.";

    private static final String LECTERN_JOB_CHANGE_FLAVOR =
            "Right-click the school's lectern, pick a villager "
                    + "and use a Block of Progress";

    private static final String VILLAGER_JOB_CHANGE_FLAVOR =
            "Right-click a villager and use Blocks of Progress";

    private SchoolQuests() {
    }

    public static boolean isSchoolQuest(Quest<ResourceLocation, ?> quest) {
        return quest.getType() == Quest.QuestType.ROOM
                && SchoolRooms.SCHOOL.equals(quest.getWantedId());
    }

    public static boolean learnedAtSchool(JobID job) {
        return !PickableRoots.ROOTS.contains(job.rootId());
    }

    public static String jobChangeFlavorText(JobID job) {
        if (learnedAtSchool(job)) {
            return LECTERN_JOB_CHANGE_FLAVOR;
        }
        return VILLAGER_JOB_CHANGE_FLAVOR;
    }

    /**
     * The school quest to post ahead of this job change, if it is learned
     * at a school. A town needs one school: a room completes only one
     * quest per recipe, so a second school quest would need a second
     * school.
     */
    public static Optional<MCQuest> schoolFirst(
            UUID batchUUID,
            JobID job,
            boolean schoolQuestPosted
    ) {
        if (schoolQuestPosted || !learnedAtSchool(job)) {
            return Optional.empty();
        }
        MCQuest school = MCQuest.standalone(
                batchUUID, null, SchoolRooms.SCHOOL
        );
        school.setFlavorText(SCHOOL_FLAVOR);
        return Optional.of(school);
    }
}
