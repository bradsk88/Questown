package ca.bradj.questown.town.quests.paths;

import ca.bradj.questown.core.advancements.TutorialTrigger;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** The rules a path batch's {@code reward} and {@code on_post} must pass. */
final class BatchOutcomesValidator {

    private BatchOutcomesValidator() {
    }

    static List<String> errors(String where, QuestPath.Batch batch) {
        List<String> errors = new ArrayList<>(rewardErrors(where, batch));
        errors.addAll(onPostErrors(where, batch.onPost()));
        return errors;
    }

    /**
     * A reward grants no negative BOP, and an arrival's reward brings the
     * villager it provisions.
     */
    private static List<String> rewardErrors(
            String where,
            QuestPath.Batch batch
    ) {
        return batch.reward()
                .map(r -> rewardErrors(where, batch.arrival(), r))
                .orElse(List.of());
    }

    private static List<String> rewardErrors(
            String where,
            boolean arrival,
            BatchReward reward
    ) {
        List<String> errors = new ArrayList<>();
        if (reward.blocksOfProgress() < 0) {
            errors.add(where + ": reward grant_bop is below 0");
        }
        if (arrival && !reward.visitorNextMorning()) {
            errors.add(where + ": an arrival's reward needs a visitor");
        }
        return errors;
    }

    private static List<String> onPostErrors(String where, OnPost onPost) {
        List<String> errors = new ArrayList<>();
        if (onPost.blocksOfProgress() < 0) {
            errors.add(where + ": on_post grant_bop is below 0");
        }
        onPost.triggers().stream()
                .filter(id -> TutorialTrigger.Triggers.fromId(id).isEmpty())
                .forEach(id -> errors.add(where + ": unknown trigger " + id));
        onPost.message().filter(String::isBlank)
                .ifPresent(m -> errors.add(where + ": blank on_post message"));
        onPost.pathToast().map(OnPost.PathToast::icon)
                .filter(icon -> !isNamespacedId(icon))
                .ifPresent(icon -> errors.add(where + ": path_toast icon"
                        + " wants a namespaced item id, got " + icon));
        return errors;
    }

    private static boolean isNamespacedId(String id) {
        return id.contains(":") && ResourceLocation.isValidResourceLocation(id);
    }
}
