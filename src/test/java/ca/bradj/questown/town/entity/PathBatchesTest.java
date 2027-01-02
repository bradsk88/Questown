package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.SchoolQuests;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.paths.QuestPath;
import ca.bradj.questown.town.quests.paths.QuestPathParser;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PathBatchesTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static QuestPath.Batch batch(String quests) {
        return QuestPathParser.parse(new Gson().fromJson("""
                {"id": "x", "batches": [{"id": "a", "quests": [%s]}]}"""
                .formatted(quests), JsonObject.class)).batches().get(0);
    }

    @Test
    void aTownWithASchoolQuest_getsNoSecondOne_sinceOneSchoolTeachesAll() {
        MCQuestBatch built = PathBatches.build(
                TestTutorialTownView.builder().build(),
                batch("""
                        {"job_change": "miner/coal"}"""),
                TutorialTownView.PHASE_PATH,
                true
        );

        assertTrue(built.getAll().stream()
                .noneMatch(SchoolQuests::isSchoolQuest));
    }

    @Test
    void revealSkills_revealsOnlySkillSteps_soOtherQuestsUnlockNothing() {
        TestTutorialTownView view = TestTutorialTownView.builder().build();

        PathBatches.revealSkills(view, batch("""
                {"skill": "crafter/wooden_shovel"},
                {"room": "questown:armory"}"""));

        assertEquals(
                List.of(new JobID("crafter", "wooden_shovel")),
                view.getRevealedSkills()
        );
    }
}
