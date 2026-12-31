package ca.bradj.questown.town;

import ca.bradj.questown.QT;
import ca.bradj.questown.gui.Ingredients;
import ca.bradj.questown.jobs.ItemProducers;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.ServerJobsRegistry;
import ca.bradj.questown.town.econ.NeededForQuest;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.Collection;
import java.util.List;

/**
 * The economics tab's "Needed for a quest" items, as ingredient keys: see
 * {@link NeededForQuest}. A producer is any villager skill, or job the town
 * knows makes the item, found the way the item jobs screen finds them.
 */
public final class TownNeededForQuest {

    private TownNeededForQuest() {
    }

    public static ImmutableList<String> keys(
            TownFlagBlockEntity unsafeTown,
            Collection<? extends LivingEntity> entities
    ) {
        ImmutableSet<JobID> unlocked =
                TownSkills.unlockedOfVillagers(unsafeTown, entities);
        ImmutableSet<JobID> skills = ImmutableSet.<JobID>builder()
                .addAll(TownSkills.ofVillagers(unsafeTown, entities))
                .addAll(unlocked)
                .build();
        List<String> questItems = unsafeTown
                .getQuestHandle().openItemQuestWants().stream()
                .map(Ingredients::asIngredient)
                .filter(TownNeededForQuest::hasKey)
                .map(Ingredients::toString)
                .toList();
        ImmutableList<String> needed = NeededForQuest.items(
                questItems,
                key -> producers(unsafeTown, skills, key),
                unlocked::contains,
                TownNeededForQuest::inputKeys
        ).asList();
        QT.GUI_LOGGER.dev(
                "[needed-for-quest] quests {}, unlocked {}, needed {}",
                questItems, unlocked, needed
        );
        return needed;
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

    private static List<String> inputKeys(JobID job) {
        return TownSkills.inputs(job).stream()
                         .filter(TownNeededForQuest::hasKey)
                         .map(Ingredients::toString)
                         .toList();
    }

    private static boolean hasKey(Ingredient ingredient) {
        return Ingredients.isTag(ingredient)
                || ingredient.getItems().length == 1;
    }
}
