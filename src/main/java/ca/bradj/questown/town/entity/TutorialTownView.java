package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.advancements.TutorialTrigger;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.MCReward;
import ca.bradj.questown.town.quests.paths.TownFacts;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.function.Consumer;


public interface TutorialTownView extends TownFacts {

    String PHASE_KICKOFF = "kickoff";
    String PHASE_HUNTER_GATHERER = "hunterGatherer";
    String PHASE_EMPTY_ROOMS = "emptyRooms";
    String PHASE_JOB_CHANGE_FOOD = "jobChangeAndFood";
    String PHASE_COOK_JOB = "cookJob";
    String PHASE_PATH = "path";
    String PHASE_PATH_ARRIVAL = "pathArrival";
    String PHASE_PATH_END = "pathEnd";
    String PHASE_MINER = "miner";
    String PHASE_NEW_JOB_ROOM = "newJobRoom";
    String PHASE_4A = "phase4a";
    String PHASE_4B = "phase4b";
    String PHASE_5 = "phase5";

    /** Whether a villager's current job is on {@code rootId}. */
    boolean anyVillagerOnRoot(String rootId);

    boolean tutorialBopGranted();

    void grantBop(int amount);

    void markTutorialBopGranted();

    void broadcastMessage(String message);

    void broadcastTutorialToast(String titleKey, String descriptionKey);

    void broadcastPathStartedToast(String nameKey, ResourceLocation iconItem);

    void fireTutorialTrigger(TutorialTrigger.Triggers trigger);


    ResourceLocation getRoomForJob(JobID job);

    MCReward makeReward(String phaseName);

    /** Adds the bed and storage quests a villager-bringing {@code reward} needs. */
    void provisionArrival(MCReward reward, Collection<ResourceLocation> wanted, Consumer<ResourceLocation> addRoomQuest);

    /** Bedroom quests still to post: the beds the town lacks, less the bedroom quests already open. */
    int bedroomQuestsNeeded();

    /** Reveals {@code skill} so the skills tab can offer it once its level and parent allow. */
    void revealSkill(JobID skill);

    /**
     * Opens the "more paths coming soon" screen for each player on the flag's
     * notification list who hasn't seen it yet.
     */
    void showPathsComingSoonToNewPlayers();
}
