package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Optional;
import java.util.Set;

/**
 * Reads a batch's {@code reward} and {@code on_post}. A value the records
 * can't hold, such as a visitor arriving at another time, fails here;
 * {@link QuestPathValidator} checks the values they can.
 */
final class BatchOutcomesParser {

    private static final Set<String> REWARD_KEYS = Set.of(
            "visitor", "grant_bop", "camp_ready_toast", "procedural_batch"
    );
    private static final Set<String> ON_POST_KEYS = Set.of(
            "triggers", "path_toast", "message", "grant_bop",
            "new_quests_notice"
    );
    /** The only arrival time a reward offers: the next morning's. */
    private static final String NEXT_MORNING = "next_morning";

    private BatchOutcomesParser() {
    }

    static Optional<BatchReward> rewardOf(String where, JsonObject json) {
        if (!json.has("reward")) {
            return Optional.empty();
        }
        JsonObject reward = PathJson.object(json, "reward");
        PathJson.rejectUnknownKeys(
                where, "reward", reward, REWARD_KEYS
        );
        return Optional.of(new BatchReward(
                visitorNextMorning(where, reward),
                PathJson.countOrZero(reward, "grant_bop"),
                PathJson.isTrue(reward, "camp_ready_toast"),
                PathJson.isTrue(reward, "procedural_batch")
        ));
    }

    static OnPost onPostOf(String where, JsonObject json) {
        if (!json.has("on_post")) {
            return OnPost.NOTHING;
        }
        JsonObject onPost = PathJson.object(json, "on_post");
        PathJson.rejectUnknownKeys(
                where, "on_post", onPost, ON_POST_KEYS
        );
        return new OnPost(
                triggers(where, onPost),
                pathToast(onPost),
                PathJson.optionalString(onPost, "message"),
                PathJson.countOrZero(onPost, "grant_bop"),
                PathJson.trueUnlessFalse(onPost, "new_quests_notice")
        );
    }

    private static boolean visitorNextMorning(
            String where,
            JsonObject reward
    ) {
        if (!reward.has("visitor")) {
            return false;
        }
        String when = PathJson.string(reward, "visitor");
        if (!NEXT_MORNING.equals(when)) {
            throw new IllegalArgumentException(where + ": a visitor"
                    + " arrives \"" + NEXT_MORNING + "\", got " + when);
        }
        return true;
    }

    private static ImmutableList<String> triggers(
            String where,
            JsonObject onPost
    ) {
        if (!onPost.has("triggers")) {
            return ImmutableList.of();
        }
        ImmutableList.Builder<String> ids = ImmutableList.builder();
        for (JsonElement e : PathJson.array(onPost, "triggers")) {
            ids.add(PathJson.stringIn(where, "triggers", e));
        }
        return ids.build();
    }

    private static Optional<OnPost.PathToast> pathToast(JsonObject onPost) {
        if (!onPost.has("path_toast")) {
            return Optional.empty();
        }
        JsonObject toast = PathJson.object(onPost, "path_toast");
        return Optional.of(new OnPost.PathToast(
                PathJson.string(toast, "name"),
                PathJson.string(toast, "icon")
        ));
    }
}
