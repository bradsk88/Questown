package ca.bradj.questown.gui;

import ca.bradj.questown.QT;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.RootIconSources;
import ca.bradj.questown.jobs.RootIcons;
import ca.bradj.questown.jobs.Work;
import ca.bradj.questown.jobs.Works;
import ca.bradj.roomrecipes.recipes.RoomRecipe;
import com.google.common.collect.ImmutableMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * {@link RootIcons} drawn from the loaded jobs and the given rooms by id.
 * Server side only: a client joined to a server has no job data.
 */
public final class TownRootIcons {

    private TownRootIcons() {
    }

    static Optional<Ingredient> of(
            String root,
            Map<ResourceLocation, RoomRecipe> rooms
    ) {
        if (!Works.isInitialized()) {
            return Optional.empty();
        }
        return RootIcons.of(root, fromWorks(rooms));
    }

    /** Each root's icon, in the roots' order, leaving out roots with none. */
    public static ImmutableMap<String, Ingredient> forRoots(
            Collection<String> roots,
            Map<ResourceLocation, RoomRecipe> rooms
    ) {
        ImmutableMap.Builder<String, Ingredient> icons = ImmutableMap.builder();
        roots.forEach(root -> of(root, rooms).ifPresent(
                icon -> icons.put(root, icon)
        ));
        return icons.build();
    }

    private static RootIconSources<Ingredient> fromWorks(
            Map<ResourceLocation, RoomRecipe> rooms
    ) {
        return new RootIconSources<>(
                Works.ids(),
                job -> work(job).parentID,
                job -> work(job).baseRoom,
                room -> firstRoomBlock(room, rooms),
                job -> Ingredient.of(work(job).icon)
        );
    }

    private static Work work(JobID job) {
        return Works.get(job).get();
    }

    /** A room missing from the rooms is a data bug, so it logs a warning. */
    static Optional<Ingredient> firstRoomBlock(
            ResourceLocation roomId,
            Map<ResourceLocation, RoomRecipe> rooms
    ) {
        Optional<RoomRecipe> room = Optional.ofNullable(rooms.get(roomId));
        if (room.isEmpty()) {
            QT.GUI_LOGGER.warn("No room recipe {} for a root icon", roomId);
        }
        return room.map(RoomRecipe::getIngredients)
                   .filter(blocks -> !blocks.isEmpty())
                   .map(blocks -> blocks.get(0));
    }
}
