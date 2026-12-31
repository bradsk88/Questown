package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.init.TagsInit;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.Quest;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Each onboarding quest shows its own flavor text, word for word. */
class TownQuestsFlavorTextTest {

    private static final ResourceLocation STORE_ROOM_MEDIUM =
            new ResourceLocation("questown", "store_room_medium");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private record FlavorTextRow(
            Supplier<List<MCQuest>> posted,
            Predicate<MCQuest> matcher,
            String flavorText
    ) {
    }

    private static Predicate<MCQuest> questWanting(
            Quest.QuestType type,
            ResourceLocation wantedId
    ) {
        return q -> q.getType() == type && wantedId.equals(q.getWantedId());
    }

    private static List<MCQuest> postedByHunterGatherer() {
        TownQuests quests = questsWithDayOneBatches();
        completeBasics(quests);
        quests.addTutorialBatches(
                TestTutorialTownView.builder().villagerCount(2).build());
        return quests.questBatches.getAll();
    }

    private static List<MCQuest> postedByCookJobBatch() {
        TownQuests quests = questsAtPhase2_5();
        quests.addTutorialBatches(
                TestTutorialTownView.builder().villagerCount(3).build());
        return quests.questBatches.getAll();
    }

    private static List<MCQuest> postedByCookFollowUp() {
        TownQuests quests = questsAtPhase2_5();
        TestTutorialTownView view = TestTutorialTownView.builder()
                .villagerCount(2)
                .villagerRoots("hunter", "cook")
                .build();
        quests.addTutorialBatches(view);
        quests.questBatches.markRecipeAsComplete(
                null, JobID.toRL(TownQuests.ONBOARDING_COOK_JOB));
        quests.postCookFollowUpIfDue(view);
        return quests.questBatches.getAll();
    }

    private static List<MCQuest> postedByCrafterBatches() {
        TownQuests quests = questsWithTwoJobChangesDone();
        quests.addTutorialBatches(
                TestTutorialTownView.builder().villagerCount(3).build());
        return quests.questBatches.getAll();
    }

    private static List<MCQuest> postedBySupplyChain() {
        TownQuests quests = questsWithCrafterDone();
        quests.addTutorialBatches(
                TestTutorialTownView.builder().villagerCount(3).build());
        return quests.questBatches.getAll();
    }

    private static Stream<Arguments> onboardingFlavorTexts() {
        return Stream.of(
                Arguments.of("stone swords", new FlavorTextRow(
                        TownQuestsFlavorTextTest::postedByHunterGatherer,
                        questWanting(Quest.QuestType.ITEM,
                                Compat.getItemId(Items.STONE_SWORD)),
                        "Craft 4 stone swords and place them "
                                + "in your store room chest."
                )),
                Arguments.of("storeroom upgrade", new FlavorTextRow(
                        TownQuestsFlavorTextTest::postedByCookJobBatch,
                        questWanting(Quest.QuestType.ROOM, STORE_ROOM_MEDIUM),
                        "Put a second chest in your storeroom."
                )),
                Arguments.of("cooked food", new FlavorTextRow(
                        TownQuestsFlavorTextTest::postedByCookFollowUp,
                        questWanting(Quest.QuestType.LOOT,
                                TagsInit.Items.VILLAGER_COOKED_FOOD
                                        .location()),
                        "Have your cook make five meals from raw food."
                )),
                Arguments.of("cook skill unlock", new FlavorTextRow(
                        TownQuestsFlavorTextTest::postedByCookFollowUp,
                        q -> q.getType() == Quest.QuestType.SKILL_UNLOCK,
                        "Once your cook levels up, open its skills tab "
                                + "and spend a Block of Progress on any skill."
                )),
                Arguments.of("crafter job change", new FlavorTextRow(
                        TownQuestsFlavorTextTest::postedByCrafterBatches,
                        questWanting(Quest.QuestType.JOB_CHANGE,
                                JobID.toRL(new JobID("crafter", "stick"))),
                        "Your village needs a crafter. Right-click the "
                                + "school's lectern, pick a villager and "
                                + "spend a Block of Progress."
                )),
                Arguments.of("bowl crafting", new FlavorTextRow(
                        TownQuestsFlavorTextTest::postedByCrafterBatches,
                        questWanting(Quest.QuestType.JOB_CHANGE,
                                JobID.toRL(new JobID("crafter", "bowl"))),
                        "Unlock Bowl Crafting on the skill tree "
                                + "with a Block of Progress."
                )),
                Arguments.of("concurrent jobs", new FlavorTextRow(
                        TownQuestsFlavorTextTest::postedBySupplyChain,
                        q -> q.getType() == Quest.QuestType.CONCURRENT_JOBS,
                        "Make sure your farmer, baker and crafter are all "
                                + "working at the same time."
                ))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("onboardingFlavorTexts")
    void postedOnboardingQuest_showsItsExactFlavorText(
            String quest,
            FlavorTextRow row
    ) {
        MCQuest posted = row.posted().get().stream()
                .filter(row.matcher())
                .findFirst()
                .orElseThrow(() -> new AssertionError(quest + " not posted"));

        assertEquals(row.flavorText(), posted.getFlavorText());
    }
}
