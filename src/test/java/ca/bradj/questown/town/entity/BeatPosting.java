package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.advancements.TutorialTrigger;
import ca.bradj.questown.town.quests.MCDelayedReward;
import ca.bradj.questown.town.quests.MCInstantReward;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.MCReward;
import ca.bradj.questown.town.quests.MCRewardContainer;
import ca.bradj.questown.town.rewards.AddBasicsBatchReward;
import ca.bradj.questown.town.rewards.AddBatchOfQuestsForVisitorReward;
import ca.bradj.questown.town.rewards.AddEmptyRoomBatchReward;
import ca.bradj.questown.town.rewards.GrantBlockOfProgressReward;
import ca.bradj.questown.town.rewards.PostFirstWorkRequestQuestReward;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * What posting a beat did: its batch, its rewards, and its effects. The
 * Java rewards that post the next Java-built beat are left out of its
 * rewards: the file opens each beat with {@code opens_after} and
 * {@code when} instead.
 */
record BeatPosting(
        List<AskedQuest> quests,
        List<String> rewards,
        List<TutorialTrigger.Triggers> triggers,
        Set<String> messages,
        int blocksOfProgress
) {

    private static final Set<Class<?>> POSTS_THE_NEXT_JAVA_BEAT = Set.of(
            AddEmptyRoomBatchReward.class,
            AddBasicsBatchReward.class,
            PostFirstWorkRequestQuestReward.class,
            AddBatchOfQuestsForVisitorReward.class
    );

    static BeatPosting of(MCQuestBatch batch, TestTutorialTownView effects) {
        return of(batch, batch.getReward(), effects);
    }

    static BeatPosting of(
            MCQuestBatch batch,
            MCReward reward,
            TestTutorialTownView effects
    ) {
        return new BeatPosting(
                batch.getAll().stream().map(AskedQuest::of).toList(),
                rewardsOf(reward),
                effects.getTriggersFired(),
                Set.copyOf(effects.getMessagesSent()),
                effects.getBopGranted()
        );
    }

    /**
     * The posting as golden-file text: one line per quest, then its
     * rewards, the triggers, the messages (sorted) and the grant.
     */
    String describe() {
        List<String> lines = new ArrayList<>();
        quests.forEach(q -> lines.add("quest " + q));
        lines.add("rewards " + rewards);
        lines.add("triggers " + triggers);
        lines.add("messages " + new TreeSet<>(messages));
        lines.add("blocks_of_progress " + blocksOfProgress);
        return String.join("\n", lines) + "\n";
    }

    private static List<String> rewardsOf(MCReward reward) {
        List<String> parts = new ArrayList<>();
        collectRewards(reward, "now", parts);
        parts.sort(String::compareTo);
        return parts;
    }

    private static void collectRewards(
            MCReward reward,
            String timing,
            List<String> parts
    ) {
        String when = timingOf(reward).orElse(timing);
        if (reward instanceof MCRewardContainer container) {
            container.getContainedRewards()
                    .forEach(r -> collectRewards(r, when, parts));
            return;
        }
        if (POSTS_THE_NEXT_JAVA_BEAT.contains(reward.getClass())) {
            return;
        }
        parts.add(when + ":" + rewardName(reward));
    }

    private static Optional<String> timingOf(MCReward reward) {
        if (reward instanceof MCInstantReward) {
            return Optional.of("now");
        }
        if (reward instanceof MCDelayedReward) {
            return Optional.of("next_morning");
        }
        return Optional.empty();
    }

    /** A Block of Progress grant by its amount; other rewards by kind. */
    private static String rewardName(MCReward reward) {
        if (reward instanceof GrantBlockOfProgressReward) {
            return reward.toNiceString();
        }
        return reward.getClass().getSimpleName();
    }
}
