package ca.bradj.questown.gui;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.function.Predicate;

/** Whether a flag crafting row shows: always, once the quest that unlocks it has been posted, or once a posted room needs its block. */
public final class FlagCraftGates {

    private FlagCraftGates() {
    }

    public static boolean visible(@Nullable ResourceLocation unlockedByQuest, Collection<ResourceLocation> postedQuests) {
        if (unlockedByQuest == null) {
            return true;
        }
        return postedQuests.contains(unlockedByQuest);
    }

    /** Whether any posted room quest needs {@code block}; each entry is one room's ingredients. */
    public static <T> boolean neededByRoom(T block, Collection<? extends Collection<? extends Predicate<T>>> postedRooms) {
        for (Collection<? extends Predicate<T>> room : postedRooms) {
            for (Predicate<T> ingredient : room) {
                if (ingredient.test(block)) {
                    return true;
                }
            }
        }
        return false;
    }
}
