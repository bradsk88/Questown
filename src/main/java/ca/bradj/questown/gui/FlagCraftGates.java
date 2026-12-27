package ca.bradj.questown.gui;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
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

    public static <K, T> List<K> roomsNeeding(T block, Map<K, ? extends Collection<? extends Predicate<T>>> postedRoomIngredients) {
        List<K> needing = new ArrayList<>();
        postedRoomIngredients.forEach((room, ingredients) -> {
            if (ingredients.stream().anyMatch(ingredient -> ingredient.test(block))) {
                needing.add(room);
            }
        });
        return needing;
    }
}
