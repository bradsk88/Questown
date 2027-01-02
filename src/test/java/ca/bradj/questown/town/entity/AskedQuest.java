package ca.bradj.questown.town.entity;

import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.Quest;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * A quest as the player sees it, and the onboarding beat its tag names,
 * less its batch and owner.
 */
record AskedQuest(
        Quest.QuestType type,
        ResourceLocation wanted,
        int count,
        Optional<ResourceLocation> from,
        String flavorText,
        boolean onboarding,
        Optional<String> pathBatch
) {
    static AskedQuest of(MCQuest q) {
        return new AskedQuest(
                q.getType(), q.getWantedId(), q.getCountNeeded(),
                q.fromRecipeID(), q.getFlavorText(), q.isOnboarding(),
                q.pathBatch()
        );
    }
}
