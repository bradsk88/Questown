package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.HeldItem;
import ca.bradj.questown.jobs.Item;
import ca.bradj.questown.town.TownState;
import com.google.common.collect.ImmutableList;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/**
 * The saved villagers whose chunks haven't loaded by the time the town wakes, leaving out any that a shutdown
 * or relocation will respawn from its absorbed journal, so each villager has one path back.
 * <p>
 * TEMPORARY STOP-GAP until villager data moves into the flag (the flag owns each villager and the entity is only
 * its body, as tried on branch townie-puppet). Bring-home, and the save gate in
 * {@code TownFlagState.putStateOnTile}, exist only because the town state is captured from loaded entities, so a
 * villager whose chunk loads late drops out of it. Once the town state comes from the flag's own villager data,
 * remove this class, {@code bringLateVillagersHome} and that gate.
 */
final class LateVillagers {

    private LateVillagers() {
    }

    static <I extends HeldItem<I, ? extends Item<?>>> ImmutableList<TownState.VillagerData<I>> notLoaded(
            Collection<TownState.VillagerData<I>> saved,
            Set<UUID> loaded,
            Set<UUID> respawning
    ) {
        return saved.stream()
                .filter(v -> !loaded.contains(v.uuid))
                .filter(v -> !respawning.contains(v.uuid))
                .collect(ImmutableList.toImmutableList());
    }
}
