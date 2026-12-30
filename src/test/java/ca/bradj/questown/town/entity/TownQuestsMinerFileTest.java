package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.SchoolQuests;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.quests.paths.QuestPath;
import ca.bradj.questown.town.quests.paths.QuestPathParser;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The miner beat, built from questown_onboarding/miner.json, asks for what
 * the Java miner beat asked for before it moved to the file: the same
 * quests in the same order, with the same counts and text, all
 * onboarding-flagged.
 */
class TownQuestsMinerFileTest {

    private static final Path DATA = Path.of(
            "src", "main", "resources", "data", "questown"
    );
    private static final JobID MINER = new JobID("miner", "coal");

    record Asked(
            Quest.QuestType type,
            ResourceLocation wanted,
            int count,
            String flavor
    ) {
        static Asked of(MCQuest quest) {
            return new Asked(
                    quest.getType(),
                    quest.getWantedId(),
                    quest.getCountNeeded(),
                    quest.getFlavorText()
            );
        }
    }

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void theMinerBeat_asksForASchool_thenTheMinersFourQuests() {
        TownQuests quests = OnboardingFilesOnDisk.townQuests();
        quests.addMiner(view());

        MCQuest school = SchoolQuests
                .schoolFirst(UUID.randomUUID(), MINER, false)
                .orElseThrow();
        assertEquals(List.of(
                Asked.of(school),
                new Asked(
                        Quest.QuestType.JOB_CHANGE,
                        JobID.toRL(MINER),
                        1,
                        "Your town needs a miner. Teach a villager the miner"
                                + " job so coal stops being hand-fed."
                ),
                new Asked(
                        Quest.QuestType.ITEM,
                        new ResourceLocation("minecraft", "wooden_pickaxe"),
                        4,
                        "Craft 4 wooden pickaxes and place them in your store"
                                + " room chest. Each miner carries one."
                ),
                new Asked(
                        Quest.QuestType.LOOT,
                        new ResourceLocation("minecraft", "coal"),
                        3,
                        "Your miner will dig coal so the furnaces keep"
                                + " running. This completes once they have"
                                + " mined 3."
                ),
                new Asked(
                        Quest.QuestType.ROOM,
                        minerJobsRoom(),
                        1,
                        "The miner needs a mineshaft to work in. Craft one at"
                                + " the town flag from stone stairs and place"
                                + " it near the flag."
                )
        ), quests.questBatches.getAll().stream().map(Asked::of).toList());
        assertTrue(quests.questBatches.getAll().stream()
                .allMatch(Quest::isOnboarding));
    }

    @Test
    void theFilesRoom_isTheMinerJobsOwnRoom_soTheyCannotDrift() {
        QuestPath.Step room = minerBatch().quests().stream()
                .filter(s -> s.kind() == QuestPath.Kind.ROOM)
                .findFirst()
                .orElseThrow();

        assertEquals(minerJobsRoom(), new ResourceLocation(room.id()));
    }

    /** A path tag would make the autotest see the fork at the miner beat. */
    @Test
    void theMinerBeat_paysTheMinersOwnReward_andCarriesNoPathTag() {
        TownQuests quests = OnboardingFilesOnDisk.townQuests();
        TestTutorialTownView view = view();

        quests.addMiner(view);

        assertEquals(
                List.of(TutorialTownView.PHASE_MINER),
                view.getRewardPhaseNames()
        );
        assertTrue(quests.questBatches.getAll().stream()
                .allMatch(q -> q.pathBatch().isEmpty()));
    }

    @Test
    void theFileIsAnArrivalBatch_soTheNewVillagerIsProvisionedFor() {
        assertTrue(minerBatch().arrival());
    }

    private static TestTutorialTownView view() {
        return TestTutorialTownView.builder().build();
    }

    private static QuestPath.Batch minerBatch() {
        Path file = DATA.resolve("questown_onboarding").resolve("miner.json");
        return QuestPathParser.parse(read(file)).batches().get(0);
    }

    private static ResourceLocation minerJobsRoom() {
        Path job = DATA.resolve("questown_jobs").resolve("miner_short.json");
        return new ResourceLocation(read(job).get("room").getAsString());
    }

    private static JsonObject read(Path file) {
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(r, JsonObject.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
