package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Set;

/** The path format and progress rules. */
class QuestPathTest {

    private static final String OUTFITTER_SHAPE = """
            {"id": "questown:outfitter", "batches": [
              {"id": "start", "arrival": true, "quests": [
                {"room": "questown:crafting_room"}, {"job_change": "crafter/stick"},
                {"loot": "minecraft:stick", "count": 8}]},
              {"id": "armor", "opens_after": ["start"], "quests": [{"room": "questown:armory"}]},
              {"id": "weapons_1", "opens_after": ["start"], "quests": [{"skill": "crafter/wooden_shovel"}]},
              {"id": "weapons_2", "opens_after": ["weapons_1"], "arrival": true,
               "quests": [{"loot": "minecraft:stone_sword", "count": 1}]}
            ]}
            """;

    private static QuestPath parse(String json) {
        return QuestPathParser.parse(new Gson().fromJson(json, JsonObject.class));
    }

    @Test
    void parse_readsBatchesQuestsAndArrivals() {
        QuestPath p = parse(OUTFITTER_SHAPE);

        Assertions.assertEquals("questown:outfitter", p.id());
        Assertions.assertEquals(List.of("start", "armor", "weapons_1", "weapons_2"),
                p.batches().stream().map(QuestPath.Batch::id).toList());
        QuestPath.Batch start = p.batches().get(0);
        Assertions.assertTrue(start.isStarter());
        Assertions.assertTrue(start.arrival());
        Assertions.assertEquals(new QuestPath.Step(QuestPath.Kind.LOOT, "minecraft:stick", 8), start.quests().get(2));
        Assertions.assertEquals(new QuestPath.Step(QuestPath.Kind.JOB_CHANGE, "crafter/stick", 1), start.quests().get(1));
        Assertions.assertFalse(p.batches().get(1).arrival());
        Assertions.assertEquals("questown:outfitter/armor", p.batchTag(p.batches().get(1)));
    }

    @Test
    void isLast_isOnlyTheFinalBatchInFileOrder() {
        QuestPath p = parse(OUTFITTER_SHAPE);

        Assertions.assertEquals(List.of(false, false, false, true), p.batches().stream().map(p::isLast).toList());
    }

    @Test
    void isLast_isFalseForAnotherPathsBatch() {
        QuestPath p = parse(OUTFITTER_SHAPE);
        QuestPath other = parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [{"level": "crafter", "at": 3}]}]}""");

        Assertions.assertFalse(p.isLast(other.batches().get(0)));
    }

    @Test
    void isLast_isFalseOnAPathWithNoBatches() {
        QuestPath empty = new QuestPath("x", ImmutableList.of());

        Assertions.assertFalse(empty.isLast(parse(OUTFITTER_SHAPE).batches().get(0)));
    }

    @Test
    void parse_readsALevelQuest_rootAndLevel() {
        QuestPath p = parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [{"level": "crafter", "at": 3}]}]}""");

        Assertions.assertEquals(new QuestPath.Step(QuestPath.Kind.LEVEL, "crafter", 3), p.batches().get(0).quests().get(0));
        Assertions.assertEquals(List.of(), QuestPathValidator.errors(p));
    }

    @Test
    void parse_readsAnItemQuest_tagAndCount() {
        QuestPath p = parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [{"item": "minecraft:saplings", "count": 8}]}]}""");

        Assertions.assertEquals(new QuestPath.Step(QuestPath.Kind.ITEM, "minecraft:saplings", 8), p.batches().get(0).quests().get(0));
        Assertions.assertEquals(List.of(), QuestPathValidator.errors(p));
    }

    @Test
    void parse_rejectsALevelQuestWithNoLevel() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [{"level": "crafter"}]}]}"""));
    }

    @Test
    void validator_flagsBlankFlavorText_soAQuestCardIsNeverEmpty() {
        QuestPath p = parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [
                  {"loot": "minecraft:coal", "count": 3,
                   "flavor_text": "  "}]}]}""");

        Assertions.assertTrue(QuestPathValidator.errors(p).stream()
                .anyMatch(e -> e.contains("blank flavor_text")));
    }

    @Test
    void validator_flagsARoomForJobThatNamesNoJob_sinceItNeedsRootSlashJob() {
        QuestPath p = parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [
                  {"room_for_job": "miner"}]}]}""");

        Assertions.assertTrue(QuestPathValidator.errors(p).stream()
                .anyMatch(e -> e.contains("root/job")));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "a room id with a capital | {\"room\": \"questown:Farm\"}",
            "an item id with a space | {\"item\": \"minecraft:oak log\"}",
            "a job with a capital | {\"job_change\": \"Miner/coal\"}",
    })
    void validator_flagsAnIdTheGameCannotRead_soTheFileIsSkippedAtLoad(
            String reason,
            String quest
    ) {
        QuestPath p = parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [%s]}]}"""
                .formatted(quest));

        Assertions.assertTrue(QuestPathValidator.errors(p).stream()
                .anyMatch(e -> e.contains("not a valid resource id")), reason);
    }

    @Test
    void validator_flagsALevelQuestNamingAJobInsteadOfARoot() {
        QuestPath p = parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [{"level": "crafter/stick", "at": 3}]}]}""");

        Assertions.assertTrue(QuestPathValidator.errors(p).stream().anyMatch(e -> e.contains("job root")));
    }

    @Test
    void parse_rejectsAQuestWithNoKind() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [{"count": 3}]}]}"""));
    }

    @Test
    void validator_acceptsTheOutfitterShape() {
        Assertions.assertEquals(List.of(), QuestPathValidator.errors(parse(OUTFITTER_SHAPE)));
    }

    @Test
    void validator_flagsUnknownOpensAfter_cycles_noStarter_badJobIds() {
        QuestPath p = parse("""
                {"id": "x", "batches": [
                  {"id": "a", "opens_after": ["b"],
                   "quests": [{"job_change": "crafter"}]},
                  {"id": "b", "opens_after": ["a", "zzz"],
                   "quests": [{"loot": "minecraft:stick", "count": 0}]}
                ]}""");

        List<String> errors = QuestPathValidator.errors(p);

        Assertions.assertTrue(errors.stream().anyMatch(e -> e.contains("no starter")), errors.toString());
        Assertions.assertTrue(errors.stream().anyMatch(e -> e.contains("unknown batch zzz")), errors.toString());
        Assertions.assertTrue(errors.stream().anyMatch(e -> e.contains("cycle")), errors.toString());
        Assertions.assertTrue(errors.stream().anyMatch(e -> e.contains("root/job")), errors.toString());
        Assertions.assertTrue(errors.stream().anyMatch(e -> e.contains("count")), errors.toString());
    }

    @Test
    void progress_startersFirst_thenBranchesInParallel_thenTheirFollowUps() {
        QuestPath p = parse(OUTFITTER_SHAPE);

        Set<String> start = Set.of("start");
        Set<String> branches = Set.of("start", "armor", "weapons_1");

        Assertions.assertEquals(List.of("start"),
                turnHasCome(p, Set.of(), Set.of()));
        Assertions.assertEquals(List.of(), turnHasCome(p, start, Set.of()));
        Assertions.assertEquals(List.of("armor", "weapons_1"),
                turnHasCome(p, start, start));
        Assertions.assertEquals(List.of("weapons_2"),
                turnHasCome(p, branches, Set.of("start", "weapons_1")));
    }

    @Test
    void progress_takenOnceAStarterIsDone_finishedWhenNothingIsLeft() {
        QuestPath p = parse(OUTFITTER_SHAPE);
        Set<String> all = Set.of("start", "armor", "weapons_1", "weapons_2");

        Assertions.assertFalse(QuestPathProgress.taken(p, Set.of()));
        Assertions.assertTrue(QuestPathProgress.taken(p, Set.of("start")));
        Assertions.assertFalse(QuestPathProgress.finished(p, Set.of("start"), Set.of("start")));
        Assertions.assertFalse(QuestPathProgress.finished(p, all, Set.of("start", "armor", "weapons_1")));
        Assertions.assertTrue(QuestPathProgress.finished(p, all, all));
    }

    @ParameterizedTest(name = "{2}")
    @CsvSource({
            "questown:outfitter/armor, true, its own batch",
            "questown:onboarding/cook, false, another path's batch",
            "questown:outfitter_plus/armor, false, a longer path id"
    })
    void ownsBatchTag_onlyItsOwn_soALongerPathIdIsNotMistakenForIt(
            String batchTag,
            boolean expected,
            String reason
    ) {
        Assertions.assertEquals(
                expected, parse(OUTFITTER_SHAPE).ownsBatchTag(batchTag), reason
        );
    }

    private static List<String> turnHasCome(
            QuestPath p,
            Set<String> posted,
            Set<String> complete
    ) {
        return ids(QuestPathProgress.turnHasCome(p, posted, complete));
    }

    private static List<String> ids(List<QuestPath.Batch> batches) {
        return batches.stream().map(QuestPath.Batch::id).toList();
    }
}
