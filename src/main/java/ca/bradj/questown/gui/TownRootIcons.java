package ca.bradj.questown.gui;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.RootIcons;
import ca.bradj.questown.jobs.Work;
import ca.bradj.questown.jobs.Works;
import ca.bradj.roomrecipes.recipes.RoomRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * {@link RootIcons} drawn from the loaded jobs and the rooms a quest card
 * knows. Server side only: a client joined to a server has no job data.
 */
public final class TownRootIcons {

    private TownRootIcons() {
    }

    public static Optional<Ingredient> of(
            String root,
            Map<ResourceLocation, RoomRecipe> rooms
    ) {
        if (!Works.isInitialized()) {
            return Optional.empty();
        }
        return RootIcons.of(root, fromWorks(rooms));
    }

    /** Each root's picture, leaving out roots that have none. */
    public static Map<String, Ingredient> forRoots(
            Collection<String> roots,
            Map<ResourceLocation, RoomRecipe> rooms
    ) {
        Map<String, Ingredient> icons = new LinkedHashMap<>();
        roots.forEach(root -> of(root, rooms).ifPresent(
                icon -> icons.put(root, icon)
        ));
        return icons;
    }

    private static RootIcons.Sources<Ingredient> fromWorks(
            Map<ResourceLocation, RoomRecipe> rooms
    ) {
        return new RootIcons.Sources<>(
                Works.ids(),
                job -> work(job).parentID,
                job -> work(job).baseRoom,
                room -> firstBlock(rooms.get(room)),
                job -> Ingredient.of(work(job).icon)
        );
    }

    private static Work work(JobID job) {
        return Works.get(job).get();
    }

    private static Optional<Ingredient> firstBlock(RoomRecipe room) {
        if (room == null || room.getIngredients().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(room.getIngredients().get(0));
    }
}
