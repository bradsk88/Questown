package ca.bradj.questown.town;

import ca.bradj.questown.QT;
import ca.bradj.questown.gui.Ingredients;
import ca.bradj.questown.jobs.ItemProducers;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.JobInputs;
import ca.bradj.questown.jobs.ServerJobsRegistry;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity;
import ca.bradj.questown.town.econ.NeededForQuest;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Ingredient keys of the items open quests wait on that no villager can
 * make yet: see {@link NeededForQuest}. A producer is any villager skill, or
 * job the town knows makes the item, as {@link ItemProducers#toShow} lists
 * them.
 */
final class TownNeededForQuest {

    private TownNeededForQuest() {
    }

    static ImmutableList<String> keys(
            TownFlagBlockEntity unsafeTown,
            Collection<? extends VisitorMobEntity> villagers
    ) {
        ImmutableSet<JobID> unlocked = TownSkills.unlockedOfVillagers(
                unsafeTown.getVillagerHandle(), villagers
        );
        ImmutableSet<JobID> skills = ImmutableSet.<JobID>builder()
                .addAll(TownSkills.ofVillagers(unsafeTown, villagers))
                .addAll(unlocked)
                .build();
        List<String> questItems = openQuestItemKeys(unsafeTown);
        ImmutableList<String> needed = NeededForQuest.items(
                questItems,
                key -> producers(unsafeTown, skills, key),
                unlocked::contains,
                job -> keysOf(JobInputs.of(job))
        ).asList();
        QT.GUI_LOGGER.dev(
                "[needed-for-quest] quests {}, unlocked {}, needed {}",
                questItems, unlocked, needed
        );
        return needed;
    }

    private static List<String> openQuestItemKeys(
            TownFlagBlockEntity unsafeTown
    ) {
        return keysOf(unsafeTown.getQuestHandle()
                                .openItemQuestWants()
                                .stream()
                                .map(Ingredients::asIngredient)
                                .toList());
    }

    private static ImmutableList<JobID> producers(
            TownFlagBlockEntity unsafeTown,
            ImmutableSet<JobID> villagerSkills,
            String itemKey
    ) {
        Ingredient item = Ingredients.fromString(itemKey);
        return ItemProducers.toShow(
                ServerJobsRegistry.getJobsKnownToProduce(
                        unsafeTown.getTownDataForDisplay(), item
                ).keySet(),
                villagerSkills,
                job -> TownSkills.detailsList(unsafeTown, job, item)
        );
    }

    private static List<String> keysOf(Collection<Ingredient> ingredients) {
        return ingredients.stream()
                          .map(TownNeededForQuest::keyOf)
                          .flatMap(Optional::stream)
                          .toList();
    }

    /**
     * The ingredient's tag or single item id. An ingredient listing several
     * items has no such key; it is logged and left out.
     */
    static Optional<String> keyOf(Ingredient ingredient) {
        if (Ingredients.isTag(ingredient)
                || ingredient.getItems().length == 1) {
            return Optional.of(Ingredients.toString(ingredient));
        }
        QT.GUI_LOGGER.dev(
                "[needed-for-quest] skipped an ingredient listing {} items",
                ingredient.getItems().length
        );
        return Optional.empty();
    }
}
