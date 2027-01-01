package ca.bradj.questown.town.entity;

import ca.bradj.questown.QT;
import ca.bradj.questown.core.init.TagsInit;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.MCQuestBatches;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.quests.paths.QuestPath;
import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Finds the onboarding beats in a town saved before its beats carried
 * onboarding.json tags. Each beat is known by its key quest, not its whole
 * shape, so older shapes (another cook job, more cooked food) still match.
 */
final class LegacyOnboarding {

    private static final Set<ResourceLocation> NEWCOMER_ROOMS = Set.of(
            SpecialQuests.BEDROOM, SpecialQuests.EMPTY_ROOM
    );

    private LegacyOnboarding() {
    }

    /**
     * Tags each beat found in {@code batches}: a done beat's batch as it
     * is; an open one is declined and {@code repost} posts the beat's
     * batch again, its progress dropped. Returns the beats upstream of a
     * found one that have no batch, which count as done.
     */
    static Set<String> convert(
            MCQuestBatches batches,
            QuestPath onboarding,
            Consumer<String> repost
    ) {
        Map<String, MCQuestBatch> beats = beatsIn(batches.getAllBatches());
        beats.forEach((id, batch) -> convertBeat(batches, id, batch, repost));
        Set<String> skipped = skippedUpstream(onboarding, beats.keySet());
        QT.QUESTS_LOGGER.info(
                "Converted saved onboarding: beats {}, counted done {}",
                beats.keySet(), skipped
        );
        return skipped;
    }

    private static void convertBeat(
            MCQuestBatches batches,
            String batchId,
            MCQuestBatch batch,
            Consumer<String> repost
    ) {
        if (batch.getAll().stream().allMatch(Quest::isComplete)) {
            tag(batch, batchId);
            return;
        }
        batches.decline(batch);
        repost.accept(batchId);
    }

    private static void tag(MCQuestBatch batch, String batchId) {
        String batchTag = OnboardingPaths.batchTag(batchId);
        batch.getAll().forEach(q -> q.setPathBatch(batchTag));
    }

    /**
     * Each beat's batch by its onboarding.json batch id, in the town's
     * batch order; the first batch found for a beat is kept. Batches with
     * a curated path's tag are never onboarding.
     */
    static Map<String, MCQuestBatch> beatsIn(List<MCQuestBatch> batches) {
        Map<String, MCQuestBatch> beats = new LinkedHashMap<>();
        boolean afterHunterGatherer = false;
        for (MCQuestBatch b : batches) {
            if (hasOtherPathsTag(b)) {
                continue;
            }
            Optional<String> beat = beatOf(b, afterHunterGatherer);
            beat.ifPresent(id -> beats.putIfAbsent(id, b));
            afterHunterGatherer |= beat
                    .filter(OnboardingPaths.HUNTER_GATHERER_BATCH::equals)
                    .isPresent();
        }
        return beats;
    }

    /**
     * The beats upstream, by {@code opens_after}, of a found beat that the
     * town has no batch for: a world older than those beats. They count as
     * done.
     */
    static Set<String> skippedUpstream(
            QuestPath onboarding,
            Collection<String> found
    ) {
        Set<String> upstream = new HashSet<>();
        found.forEach(id -> addUpstream(onboarding, id, upstream));
        upstream.removeAll(found);
        return upstream;
    }

    private static void addUpstream(
            QuestPath onboarding,
            String batchId,
            Set<String> upstream
    ) {
        onboarding.batch(batchId).ifPresent(b -> b.opensAfter().stream()
                .filter(upstream::add)
                .forEach(after -> addUpstream(onboarding, after, upstream)));
    }

    private static boolean hasOtherPathsTag(MCQuestBatch batch) {
        return batch.getAll().stream()
                .flatMap(q -> q.pathBatch().stream())
                .anyMatch(tag -> OnboardingPaths.batchIdIn(tag).isEmpty());
    }

    private static Optional<String> beatOf(
            MCQuestBatch batch,
            boolean afterHunterGatherer
    ) {
        Optional<String> tagged = taggedBeat(batch);
        if (tagged.isPresent()) {
            return tagged;
        }
        return untaggedBeat(batch, afterHunterGatherer);
    }

    private static Optional<String> taggedBeat(MCQuestBatch batch) {
        return batch.getAll().stream()
                .flatMap(q -> q.pathBatch().stream())
                .flatMap(tag -> OnboardingPaths.batchIdIn(tag).stream())
                .findFirst();
    }

    /**
     * The key-quest checks, most specific first: a hunter batch can also
     * ask for a bedroom.
     */
    private static Optional<String> untaggedBeat(
            MCQuestBatch batch,
            boolean afterHunterGatherer
    ) {
        if (holds(batch, q -> isLoot(q, rawFood()))) {
            return Optional.of(OnboardingPaths.HUNTER_GATHERER_BATCH);
        }
        if (holds(batch, q -> q.isOnboarding() && isLoot(q, cookedFood()))) {
            return Optional.of(OnboardingPaths.COOK_FOLLOW_UP_BATCH);
        }
        if (holds(batch, q -> isOnboardingJobChangeOn(q, "cook"))) {
            return Optional.of(OnboardingPaths.COOK_BATCH);
        }
        if (holds(batch, q -> isOnboardingJobChangeOn(q, "miner"))) {
            return Optional.of(OnboardingPaths.MINER_BATCH);
        }
        if (holds(batch, LegacyOnboarding::isFirstWorkRequest)) {
            return Optional.of(OnboardingPaths.FIRST_WORK_REQUEST_BATCH);
        }
        return roomBeat(batch, afterHunterGatherer);
    }

    private static Optional<String> roomBeat(
            MCQuestBatch batch,
            boolean afterHunterGatherer
    ) {
        if (holds(batch, q -> wants(q, SpecialQuests.JOB_BOARD))) {
            return Optional.of(OnboardingPaths.BASICS_BATCH);
        }
        if (holds(batch, q -> wants(q, SpecialQuests.TOWN_GATE))) {
            return Optional.of(OnboardingPaths.GATE_BATCH);
        }
        if (holds(batch, q -> wants(q, SpecialQuests.CAMPFIRE))) {
            return Optional.of(OnboardingPaths.CAMPFIRE_BATCH);
        }
        if (afterHunterGatherer && isBedroomBeatBatch(batch)) {
            return Optional.of(OnboardingPaths.BEDROOM_BATCH);
        }
        if (!afterHunterGatherer && holds(batch, q -> q.isOnboarding()
                && wants(q, SpecialQuests.EMPTY_ROOM))) {
            return Optional.of(OnboardingPaths.EMPTY_ROOM_BATCH);
        }
        return Optional.empty();
    }

    /**
     * Older worlds' bedroom beat asked for an empty room. An arrival's
     * bedroom batch is not onboarding.
     */
    private static boolean isBedroomBeatBatch(MCQuestBatch batch) {
        return !batch.getAll().isEmpty() && batch.getAll().stream()
                .allMatch(q -> q.isOnboarding()
                        && NEWCOMER_ROOMS.contains(q.getWantedId()));
    }

    private static boolean holds(MCQuestBatch batch, Predicate<MCQuest> key) {
        return batch.getAll().stream().anyMatch(key);
    }

    private static boolean isFirstWorkRequest(MCQuest quest) {
        return quest.getType() == Quest.QuestType.FIRST_WORK_REQUEST;
    }

    private static boolean wants(MCQuest quest, ResourceLocation id) {
        return id.equals(quest.getWantedId());
    }

    private static boolean isLoot(MCQuest quest, ResourceLocation item) {
        return quest.getType() == Quest.QuestType.LOOT && wants(quest, item);
    }

    private static boolean isOnboardingJobChangeOn(MCQuest quest, String root) {
        return quest.isOnboarding()
                && quest.getType() == Quest.QuestType.JOB_CHANGE
                && root.equals(JobID.fromRL(quest.getWantedId()).rootId());
    }

    private static ResourceLocation rawFood() {
        return TagsInit.Items.VILLAGER_SIMPLE_FURNACE_FOOD_RAW.location();
    }

    private static ResourceLocation cookedFood() {
        return TagsInit.Items.VILLAGER_COOKED_FOOD.location();
    }
}
