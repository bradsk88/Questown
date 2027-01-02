package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.SchoolQuests;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.quests.paths.QuestPath;
import ca.bradj.questown.town.quests.paths.QuestPathParser;
import ca.bradj.questown.town.special.SpecialQuests;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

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

    private static MCQuest questOfType(
            MCQuestBatch batch,
            Quest.QuestType type
    ) {
        return batch.getAll().stream()
                .filter(q -> q.getType() == type)
                .filter(q -> !SchoolQuests.isSchoolQuest(q))
                .findFirst()
                .orElseThrow();
    }

    static Stream<Arguments> batchesByJobChanges() {
        return Stream.of(
                Arguments.of(
                        "one job change names the job",
                        "{\"job_change\": \"miner/coal\"},"
                                + " {\"room\": \"questown:farm\"}",
                        Optional.of(new JobID("miner", "coal"))
                ),
                Arguments.of(
                        "no job change names none",
                        "{\"room\": \"questown:farm\"}",
                        Optional.empty()
                ),
                Arguments.of(
                        "two job changes leave it ambiguous",
                        "{\"job_change\": \"miner/coal\"},"
                                + " {\"job_change\": \"crafter/stick\"}",
                        Optional.empty()
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("batchesByJobChanges")
    void jobOfOnlyJobChange_namesAJobOnlyWhenOneJobChangeLeavesNoDoubt(
            String reason,
            String quests,
            Optional<JobID> expected
    ) {
        assertEquals(
                expected,
                PathBatches.jobOfOnlyJobChange(batch(quests)),
                reason
        );
    }

    private static MCQuestBatch build(QuestPath.Batch batch) {
        return PathBatches.build(
                TestTutorialTownView.builder().build(),
                batch,
                TutorialTownView.PHASE_PATH,
                false
        );
    }

    static Stream<Arguments> flavorTexts() {
        return Stream.of(
                Arguments.of(
                        "a step's flavor text lets a file reword its quest",
                        """
                        {"loot": "minecraft:stick", "count": 8,
                         "flavor_text": "Bring back sticks."}""",
                        Quest.QuestType.LOOT,
                        "Bring back sticks."
                ),
                Arguments.of(
                        "an unset flavor text keeps the quest's default",
                        """
                        {"job_change": "crafter/stick"}""",
                        Quest.QuestType.JOB_CHANGE,
                        SchoolQuests.jobChangeFlavorText(
                                new JobID("crafter", "stick")
                        )
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("flavorTexts")
    void build_usesTheStepsFlavorText_elseTheQuestsDefault(
            String reason,
            String questJson,
            Quest.QuestType type,
            String expected
    ) {
        MCQuestBatch built = build(batch(questJson));

        assertEquals(
                expected,
                questOfType(built, type).getFlavorText(),
                reason
        );
    }

    @Test
    void aRoomForJob_asksForTheJobsRoom_soADataPackCanMoveTheQuest() {
        ResourceLocation mine = new ResourceLocation("questown", "mine");
        TestTutorialTownView view = TestTutorialTownView.builder()
                .roomForJob(mine)
                .build();

        MCQuestBatch built = PathBatches.build(
                view,
                batch("""
                        {"room_for_job": "miner/coal"}"""),
                TutorialTownView.PHASE_PATH,
                false
        );

        assertEquals(
                mine,
                questOfType(built, Quest.QuestType.ROOM).getWantedId()
        );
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

    static Stream<Arguments> questsByKind() {
        return Stream.of(
                Arguments.of(
                        "an upgrade is a room quest built from the old room",
                        "{\"upgrade\": \"questown:big_bedroom\","
                                + " \"from\": \"questown:bedroom\"}",
                        Quest.QuestType.ROOM,
                        new ResourceLocation("questown", "big_bedroom"),
                        Optional.of(new ResourceLocation("questown", "bedroom"))
                ),
                Arguments.of(
                        "a bare-root skill takes any skill on that root",
                        "{\"skill\": \"cook\"}",
                        Quest.QuestType.SKILL_UNLOCK,
                        new ResourceLocation("questown", "skill_unlock/cook"),
                        Optional.empty()
                ),
                Arguments.of(
                        "a work request is the first-work-request quest",
                        "{\"work_request\": \"first\"}",
                        Quest.QuestType.FIRST_WORK_REQUEST,
                        SpecialQuests.FIRST_WORK_REQUEST,
                        Optional.empty()
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("questsByKind")
    void eachKind_buildsTheQuestTheJavaOnboardingPosts(
            String reason,
            String quests,
            Quest.QuestType type,
            ResourceLocation wanted,
            Optional<ResourceLocation> from
    ) {
        MCQuest built = questOfType(build(batch(quests)), type);

        assertEquals(wanted, built.getWantedId(), reason);
        assertEquals(from, built.fromRecipeID(), reason);
    }

    @Test
    void revealSkills_skipsABareRootSkill_sinceItNamesNoSkillToReveal() {
        TestTutorialTownView view = TestTutorialTownView.builder().build();

        PathBatches.revealSkills(view, batch("""
                {"skill": "cook"}"""));

        assertEquals(List.of(), view.getRevealedSkills());
    }

    @ParameterizedTest(name = "{0} bed(s) short -> {1} skill(s)")
    @CsvSource({
            "0, 0",
            "1, 1"
    })
    void revealSkills_skipsAQuestItsWhenLeftOut_soNoSkillShowsWithoutIt(
            int bedsShort,
            int expectedSkills
    ) {
        TestTutorialTownView view = TestTutorialTownView.builder()
                .bedroomQuestsNeeded(bedsShort)
                .build();

        PathBatches.revealSkills(view, batch("""
                {"room": "questown:farm"},
                {"skill": "cook/extract",
                 "when": {"beds_short_at_least": 1}}"""));

        assertEquals(expectedSkills, view.getRevealedSkills().size());
    }

    @ParameterizedTest(name = "{0} bed(s) short -> {1} quest(s)")
    @CsvSource({
            "0, 1",
            "1, 2",
            "2, 2"
    })
    void aQuestsWhen_decidesAtPostTimeWhetherItJoinsTheBatch(
            int bedsShort,
            int expectedQuests
    ) {
        TestTutorialTownView view = TestTutorialTownView.builder()
                .bedroomQuestsNeeded(bedsShort)
                .build();
        QuestPath.Batch batch = batch("""
                {"room": "questown:farm"},
                {"room": "questown:bedroom",
                 "when": {"beds_short_at_least": 1}}""");

        MCQuestBatch built = PathBatches.build(
                view, batch, TutorialTownView.PHASE_PATH, false
        );

        assertEquals(expectedQuests, built.getAll().size());
    }

    private static QuestPath.QuestRef ref(String batchId, String quest) {
        return new QuestPath.QuestRef(
                "x", batchId, batch(quest).quests().get(0)
        );
    }

    private static final QuestPath.QuestRef COOK_CHANGE_IN_X_COOK =
            ref("cook", "{\"job_change\": \"cook/extract\"}");

    private static final QuestPath.QuestRef BIG_FARM_IN_X_FARM = ref(
            "farm",
            "{\"upgrade\": \"questown:big_farm\","
                    + " \"from\": \"questown:farm\"}"
    );

    private static MCQuest tagged(MCQuest q, String tag, boolean complete) {
        q.setPathBatch(tag);
        return complete ? q.completed(null) : q;
    }

    private static MCQuest jobChange(
            JobID job,
            String tag,
            boolean complete
    ) {
        return tagged(
                MCQuest.jobChange(UUID.randomUUID(), null, job),
                tag,
                complete
        );
    }

    private static MCQuest bigFarmUpgrade(String tag) {
        return tagged(MCQuest.upgrade(
                UUID.randomUUID(), null,
                new ResourceLocation("questown", "farm"),
                new ResourceLocation("questown", "big_farm")
        ), tag, true);
    }

    static Stream<Arguments> questsAgainstARef() {
        JobID cook = new JobID("cook", "extract");
        return Stream.of(
                Arguments.of("the complete quest in its batch is done",
                        jobChange(cook, "x/cook", true),
                        COOK_CHANGE_IN_X_COOK, true),
                Arguments.of("an open quest is not done yet",
                        jobChange(cook, "x/cook", false),
                        COOK_CHANGE_IN_X_COOK, false),
                Arguments.of("the same quest in another batch is not it",
                        jobChange(cook, "x/miner", true),
                        COOK_CHANGE_IN_X_COOK, false),
                Arguments.of("a different job in the same batch is not it",
                        jobChange(new JobID("miner", "coal"), "x/cook", true),
                        COOK_CHANGE_IN_X_COOK, false),
                Arguments.of("an upgrade is matched by the room it builds",
                        bigFarmUpgrade("x/farm"),
                        BIG_FARM_IN_X_FARM, true)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("questsAgainstARef")
    void isDone_matchesTheQuestByWhatItAsksAndItsBatchTag(
            String reason,
            MCQuest quest,
            QuestPath.QuestRef ref,
            boolean expected
    ) {
        assertEquals(expected, PathBatches.isDone(
                TestTutorialTownView.builder().build(),
                List.of(quest),
                ref
        ), reason);
    }
}
