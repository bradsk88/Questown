package ca.bradj.questown.town.quests.paths;

import ca.bradj.questown.core.init.TagsInit;
import ca.bradj.questown.town.special.SpecialQuests;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Every shipped path and onboarding file parses, passes
 * {@link QuestPathValidator}, and names jobs and rooms that exist.
 */
class QuestPathDataTest {

    private static final Path DATA = Path.of("src", "main", "resources", "data", "questown");
    private static final Path BLOCKSTATES = Path.of(
            "src", "main", "resources", "assets", "questown", "blockstates"
    );
    private static final String BLOCK_ROOM_PREFIX =
            "block_room/block.questown.";
    private static final Gson GSON = new Gson();
    private static final List<String> ARMOR_MATERIALS = List.of("leather", "iron", "golden", "diamond");
    private static final List<String> ARMOR_PIECES = List.of("boots", "helmet", "leggings", "chestplate");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"questown_paths", "questown_onboarding"})
    void everyFileIn_parsesValidatesAndNamesRealJobsAndRooms(String directory)
            throws IOException {
        List<Path> files = files(DATA.resolve(directory));
        Assertions.assertFalse(files.isEmpty(), "no files in " + directory);

        Set<String> jobs = jobIds();
        List<String> problems = new ArrayList<>();
        for (Path f : files) {
            problems.addAll(pathProblems(QuestPathParser.parse(read(f)), jobs));
        }
        Assertions.assertEquals(List.of(), problems);
    }

    @Test
    void everyOnboardingFile_passesTheOnboardingRules_soNoBeatIsDropped()
            throws IOException {
        List<String> problems = new ArrayList<>();
        for (Path f : files(DATA.resolve("questown_onboarding"))) {
            QuestPath path = QuestPathParser.parse(read(f));
            problems.addAll(OnboardingPathValidator.errors(path));
        }
        Assertions.assertEquals(List.of(), problems);
    }

    @Test
    void theOnboardingFile_startsWithTheCampfireAndTheGate_asANewFlagPosts()
            throws IOException {
        Assertions.assertEquals(
                List.of("campfire", "gate"),
                onboarding().batches().stream()
                        .filter(QuestPath.Batch::isStarter)
                        .map(QuestPath.Batch::id)
                        .toList()
        );
    }

    @Test
    void theOnboardingFilesBatches_areTheNamedBeats_soJavaLookupsFindThem()
            throws IOException {
        Assertions.assertEquals(
                Set.of(
                        OnboardingPaths.CAMPFIRE_BATCH,
                        OnboardingPaths.GATE_BATCH,
                        OnboardingPaths.EMPTY_ROOM_BATCH,
                        OnboardingPaths.BASICS_BATCH,
                        OnboardingPaths.FIRST_WORK_REQUEST_BATCH,
                        OnboardingPaths.HUNTER_GATHERER_BATCH,
                        OnboardingPaths.BEDROOM_BATCH,
                        OnboardingPaths.COOK_BATCH,
                        OnboardingPaths.COOK_FOLLOW_UP_BATCH,
                        OnboardingPaths.MINER_BATCH
                ),
                onboarding().batches().stream()
                        .map(QuestPath.Batch::id)
                        .collect(Collectors.toSet())
        );
    }

    static Stream<Arguments> questFlagReaders() {
        String rawFood = TagsInit.Items.VILLAGER_SIMPLE_FURNACE_FOOD_RAW
                .location().toString();
        return Stream.of(
                Arguments.of(
                        QuestPath.StepFlag.HOLDS_ARRIVALS,
                        "the arrival gate opens on the raw-food loot quest",
                        Set.of(QuestPath.Kind.LOOT + " " + rawFood)
                ),
                Arguments.of(
                        QuestPath.StepFlag.ENDS_BOARD_BUBBLE,
                        "the board bubble ends on the first work request",
                        Set.of(QuestPath.Kind.WORK_REQUEST + " first")
                )
        );
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("questFlagReaders")
    void theOnboardingFilesQuestFlag_sitsOnTheQuestItsJavaCheckReads(
            QuestPath.StepFlag flag,
            String why,
            Set<String> expected
    ) throws IOException {
        Assertions.assertEquals(
                expected,
                onboarding().batches().stream()
                        .flatMap(b -> b.quests().stream())
                        .filter(step -> step.has(flag))
                        .map(step -> step.kind() + " " + step.id())
                        .collect(Collectors.toSet()),
                why
        );
    }

    @Test
    void theCampNights_endWithTheTownGateBatch_asTheJavaToastCheckReads()
            throws IOException {
        QuestPath onboarding = onboarding();
        String until = onboarding.batch(OnboardingPaths.CAMPFIRE_BATCH)
                .flatMap(QuestPath.Batch::campNightsUntil)
                .orElseThrow();

        Assertions.assertTrue(onboarding.batch(until).orElseThrow()
                .quests().stream()
                .anyMatch(step -> step.kind() == QuestPath.Kind.ROOM
                        && step.id().equals(SpecialQuests.TOWN_GATE.toString())
                ));
    }

    private static QuestPath onboarding() throws IOException {
        return QuestPathParser.parse(read(
                DATA.resolve("questown_onboarding").resolve("onboarding.json")
        ));
    }

    private static List<String> pathProblems(QuestPath path, Set<String> jobs) {
        List<String> problems =
                new ArrayList<>(QuestPathValidator.errors(path));
        for (QuestPath.Batch b : path.batches()) {
            for (QuestPath.Step s : b.quests()) {
                problems.addAll(stepProblems(path.batchTag(b), s, jobs));
            }
        }
        return problems;
    }

    @ParameterizedTest(name = "{0} exists: {1} ({2})")
    @CsvSource({
            "questown:special_quest.campfire, true,"
                    + " a special quest has no recipe file",
            "questown:special_quest.no_such_quest, false, nor does a typo",
            "questown:block_room/block.questown.mineshaft, true,"
                    + " a block room has no recipe file",
            "questown:block_room/block.questown.no_such_block, false,"
                    + " a typo fails the data test"
    })
    void aRoomWithNoRecipeFile_existsExactlyWhenItsBlockOrQuestDoes(
            String roomId,
            boolean exists,
            String why
    ) {
        Assertions.assertEquals(exists, roomExists(roomId), why);
    }

    @Test
    void outfitterShipsTheFirstCut() throws IOException {
        QuestPath p = QuestPathParser.parse(read(DATA.resolve("questown_paths").resolve("outfitter.json")));

        Assertions.assertEquals(List.of("start", "train_crafter_2", "train_crafter_3", "tools", "armor", "weapons_1", "train_crafter_5", "weapons_2", "showcase"),
                p.batches().stream().map(QuestPath.Batch::id).toList());
        Assertions.assertEquals(List.of(true, false, false, false, false, false, false, true, false),
                p.batches().stream().map(QuestPath.Batch::arrival).toList(), "plan ruling 19");
    }

    /** A batch that names a skill opens only after a level quest reaches the skill's level. */
    @Test
    void everyNamedSkill_isLearnableWhenItsBatchOpens() throws IOException {
        Map<String, Integer> gates = skillLevelGates();
        List<String> problems = new ArrayList<>();
        for (Path f : files(DATA.resolve("questown_paths"))) {
            QuestPath path = QuestPathParser.parse(read(f));
            Map<String, QuestPath.Batch> byId = new HashMap<>();
            path.batches().forEach(b -> byId.put(b.id(), b));
            for (QuestPath.Batch b : path.batches()) {
                for (QuestPath.Step s : b.quests()) {
                    if (s.kind() != QuestPath.Kind.SKILL) {
                        continue;
                    }
                    String root = s.id().split("/")[0];
                    int gate = gates.getOrDefault(s.id(), DEFAULT_LEVEL);
                    int trained = trainedLevel(root, b, byId, new HashSet<>());
                    if (gate > 1 && trained < gate) {
                        problems.add(path.batchTag(b) + ": " + s.id() + " needs level " + gate
                                + " but the batch opens after level " + trained);
                    }
                }
            }
        }
        Assertions.assertEquals(List.of(), problems);
    }

    /** That level quest asks for exactly the level the skills need. */
    @Test
    void everySkillBatch_waitsOnlyForTheLevelItNeeds() throws IOException {
        Map<String, Integer> gates = skillLevelGates();
        List<String> problems = new ArrayList<>();
        for (Path f : files(DATA.resolve("questown_paths"))) {
            QuestPath path = QuestPathParser.parse(read(f));
            Map<String, QuestPath.Batch> byId = new HashMap<>();
            path.batches().forEach(b -> byId.put(b.id(), b));
            for (QuestPath.Batch b : path.batches()) {
                Map<String, Integer> needed = new HashMap<>();
                for (QuestPath.Step s : b.quests()) {
                    if (s.kind() == QuestPath.Kind.SKILL) {
                        needed.merge(s.id().split("/")[0], gates.getOrDefault(s.id(), DEFAULT_LEVEL), Math::max);
                    }
                }
                needed.forEach((root, gate) -> {
                    int trained = directLevelGate(root, b, byId);
                    if (trained > gate) {
                        problems.add(path.batchTag(b) + ": skills need " + root + " level " + gate
                                + " but the batch waits for level " + trained);
                    }
                });
            }
        }
        Assertions.assertEquals(List.of(), problems);
    }

    /** A named skill's tree parent is unlocked by then: the path's job change, or a skill named earlier in the batch or before it. */
    @Test
    void everyNamedSkill_isInTheTreeWhenItsQuestAsksForIt() throws IOException {
        Map<String, String> parents = skillParents();
        List<String> problems = new ArrayList<>();
        for (Path f : files(DATA.resolve("questown_paths"))) {
            QuestPath path = QuestPathParser.parse(read(f));
            Map<String, QuestPath.Batch> byId = new HashMap<>();
            path.batches().forEach(b -> byId.put(b.id(), b));
            for (QuestPath.Batch b : path.batches()) {
                Set<String> unlocked = unlockedBefore(b, byId, new HashSet<>());
                for (QuestPath.Step s : b.quests()) {
                    if (s.kind() == QuestPath.Kind.JOB_CHANGE || s.kind() == QuestPath.Kind.SKILL) {
                        String parent = parents.get(s.id());
                        if (s.kind() == QuestPath.Kind.SKILL && parent != null && !unlocked.contains(parent)) {
                            problems.add(path.batchTag(b) + ": " + s.id() + " is under " + parent
                                    + ", which the path hasn't unlocked yet");
                        }
                        unlocked.add(s.id());
                    }
                }
            }
        }
        Assertions.assertEquals(List.of(), problems);
    }

    private static Set<String> unlockedBefore(QuestPath.Batch b, Map<String, QuestPath.Batch> byId, Set<String> seen) {
        Set<String> unlocked = new HashSet<>();
        for (String after : b.opensAfter()) {
            QuestPath.Batch a = byId.get(after);
            if (a == null || !seen.add(after)) {
                continue;
            }
            for (QuestPath.Step s : a.quests()) {
                if (s.kind() == QuestPath.Kind.JOB_CHANGE || s.kind() == QuestPath.Kind.SKILL) {
                    unlocked.add(s.id());
                }
            }
            unlocked.addAll(unlockedBefore(a, byId, seen));
        }
        return unlocked;
    }

    /** Parents from the job files; generated armor jobs have no file and are left out. */
    private static Map<String, String> skillParents() throws IOException {
        Map<String, String> parents = new HashMap<>();
        for (Path f : files(DATA.resolve("questown_jobs"))) {
            JsonObject job = read(f);
            if (job.has("id") && job.has("parent") && !job.get("parent").isJsonNull()) {
                parents.put(job.get("id").getAsString(), job.get("parent").getAsString());
            }
        }
        return parents;
    }

    private static int directLevelGate(String root, QuestPath.Batch b, Map<String, QuestPath.Batch> byId) {
        int best = 1;
        for (String after : b.opensAfter()) {
            QuestPath.Batch a = byId.get(after);
            if (a == null) {
                continue;
            }
            for (QuestPath.Step s : a.quests()) {
                if (s.kind() == QuestPath.Kind.LEVEL && s.id().equals(root)) {
                    best = Math.max(best, s.count());
                }
            }
        }
        return best;
    }

    private static int trainedLevel(String root, QuestPath.Batch b, Map<String, QuestPath.Batch> byId, Set<String> seen) {
        int best = 1;
        for (String after : b.opensAfter()) {
            QuestPath.Batch a = byId.get(after);
            if (a == null || !seen.add(after)) {
                continue;
            }
            for (QuestPath.Step s : a.quests()) {
                if (s.kind() == QuestPath.Kind.LEVEL && s.id().equals(root)) {
                    best = Math.max(best, s.count());
                }
            }
            best = Math.max(best, trainedLevel(root, a, byId, seen));
        }
        return best;
    }

    /** Work.DEFAULT_AVAILABLE_AT_LEVEL; Work can't load in a unit test. */
    private static final int DEFAULT_LEVEL = 2;

    private static Map<String, Integer> skillLevelGates() throws IOException {
        Map<String, Integer> gates = new HashMap<>();
        for (Path f : files(DATA.resolve("questown_jobs"))) {
            JsonObject job = read(f);
            if (job.has("id") && job.has("available_at_level")) {
                gates.put(job.get("id").getAsString(), job.get("available_at_level").getAsInt());
            }
        }
        for (String m : ARMOR_MATERIALS) {
            for (String p : ARMOR_PIECES) {
                gates.put("crafter/" + m + "_" + p, ca.bradj.questown.jobs.ArmorTierLevels.forPrefix(m));
            }
        }
        return gates;
    }

    private static List<String> stepProblems(String where, QuestPath.Step s, Set<String> jobs) {
        return switch (s.kind()) {
            case JOB_CHANGE, ROOM_FOR_JOB -> jobProblems(where, s.id(), jobs);
            case SKILL -> s.namesOneSkill()
                    ? jobProblems(where, s.id(), jobs)
                    : rootProblems(where, s.id(), jobs);
            case ROOM -> roomProblems(where, s.id());
            case UPGRADE -> upgradeProblems(where, s);
            case ITEM, LOOT -> s.id().contains(":") ? List.of() : List.of(where + ": " + s.kind() + " wants a namespaced id " + s.id());
            case LEVEL -> rootProblems(where, s.id(), jobs);
            case WORK_REQUEST -> List.of();
        };
    }

    private static List<String> jobProblems(
            String where,
            String job,
            Set<String> jobs
    ) {
        if (jobs.contains(job)) {
            return List.of();
        }
        return List.of(where + ": no job " + job);
    }

    private static List<String> rootProblems(
            String where,
            String root,
            Set<String> jobs
    ) {
        if (jobs.stream().anyMatch(j -> j.startsWith(root + "/"))) {
            return List.of();
        }
        return List.of(where + ": no job root " + root);
    }

    private static List<String> roomProblems(String where, String room) {
        if (roomExists(room)) {
            return List.of();
        }
        return List.of(where + ": no room recipe " + room);
    }

    /** Both rooms of an upgrade need a recipe: the old one is matched too. */
    private static List<String> upgradeProblems(
            String where,
            QuestPath.Step s
    ) {
        List<String> problems = new ArrayList<>(roomProblems(where, s.id()));
        s.from().ifPresent(from -> problems.addAll(roomProblems(where, from)));
        return problems;
    }

    private static boolean roomExists(String id) {
        if (SpecialQuests.isSpecialQuestId(new ResourceLocation(id))) {
            return true;
        }
        String[] parts = id.split(":");
        if (parts.length != 2 || !"questown".equals(parts[0])) {
            return false;
        }
        if (parts[1].startsWith(BLOCK_ROOM_PREFIX)) {
            return blockExists(parts[1].substring(BLOCK_ROOM_PREFIX.length()));
        }
        Path recipe = DATA.resolve("recipes").resolve(parts[1] + ".json");
        return Files.exists(recipe);
    }

    private static boolean blockExists(String blockName) {
        return Files.exists(BLOCKSTATES.resolve(blockName + ".json"));
    }

    private static Set<String> jobIds() throws IOException {
        Set<String> ids = new HashSet<>();
        for (Path f : files(DATA.resolve("questown_jobs"))) {
            JsonObject job = read(f);
            if (job.has("id")) {
                ids.add(job.get("id").getAsString());
            }
        }
        for (String m : ARMOR_MATERIALS) {
            for (String p : ARMOR_PIECES) {
                ids.add("crafter/" + m + "_" + p);
            }
        }
        return ids;
    }

    private static List<Path> files(Path dir) throws IOException {
        try (Stream<Path> s = Files.list(dir)) {
            return s.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }
    }

    private static JsonObject read(Path f) throws IOException {
        try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            return GSON.fromJson(r, JsonObject.class);
        }
    }
}
