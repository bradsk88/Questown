package ca.bradj.questown.gui;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public final class FlagCraftGates {

    private FlagCraftGates() {
    }

    public static boolean visible(@Nullable ResourceLocation unlockedByQuest, Collection<ResourceLocation> postedQuests) {
        if (unlockedByQuest == null) {
            return true;
        }
        return postedQuests.contains(unlockedByQuest);
    }

    /** A row kept for towns past onboarding; any other row ignores it. */
    static boolean visiblePastOnboarding(
            boolean pastOnboardingOnly,
            boolean pastOnboarding
    ) {
        return !pastOnboardingOnly || pastOnboarding;
    }

    /**
     * A row with only {@code pastOnboardingOnly} or only
     * {@code waitsForARoomThatNeedsIt} waits for that gate. A row with both
     * shows once either opens: past onboarding, or a posted room quest needs
     * its block, so a room quest posted during onboarding can still be built.
     */
    public static boolean visibleForTownProgress(
            boolean pastOnboardingOnly,
            boolean pastOnboarding,
            boolean waitsForARoomThatNeedsIt,
            boolean aPostedRoomNeedsIt
    ) {
        boolean onboardingOpens = visiblePastOnboarding(
                pastOnboardingOnly, pastOnboarding
        );
        boolean roomOpens = !waitsForARoomThatNeedsIt || aPostedRoomNeedsIt;
        if (pastOnboardingOnly && waitsForARoomThatNeedsIt) {
            return onboardingOpens || roomOpens;
        }
        return onboardingOpens && roomOpens;
    }

    public static <K, T> List<K> roomsNeeding(
            T block,
            Map<K, ? extends Collection<? extends Predicate<T>>> roomIngredients
    ) {
        List<K> needing = new ArrayList<>();
        roomIngredients.forEach((room, ingredients) -> {
            if (ingredients.stream().anyMatch(i -> i.test(block))) {
                needing.add(room);
            }
        });
        return needing;
    }
}
