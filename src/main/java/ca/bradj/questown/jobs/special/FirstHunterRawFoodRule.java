package ca.bradj.questown.jobs.special;

import ca.bradj.questown.core.init.TagsInit;
import ca.bradj.questown.integration.jobs.AfterGenerateResultsEvent;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import ca.bradj.questown.town.interfaces.QuestsHolder;
import ca.bradj.questown.town.quests.LootDeliveries;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.Quest;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;

/**
 * Adds a mutton to a hunt's results while the town's raw-food quest is open, once per town, so the quest
 * closes on the first delivery. The guarantee is used up when raw food first reaches the open quest.
 */
public class FirstHunterRawFoodRule extends JobPhaseModifier {

    public static final Item ITEM = Items.MUTTON;

    public static final LootDeliveries.Listener LOOT_DELIVERY_LISTENER = FirstHunterRawFoodRule::beforeLootDelivered;

    @Override
    public void afterGenerateResults(AfterGenerateResultsEvent event) {
        super.afterGenerateResults(event);
        if (!shouldPrepend(event.flag())) {
            return;
        }
        List<MCHeldItem> out = new ArrayList<>();
        out.add(MCHeldItem.fromMCItemStack(new ItemStack(ITEM)));
        out.addAll(event.results());
        event.replaceResults().accept(out);
    }

    /** Registered with {@code LootDeliveries}: raw food reaching the open raw-food quest uses up the guarantee. */
    public static void beforeLootDelivered(TownFlagBlockEntity flag, MCTownItem item) {
        if (flag.isFirstHunterLootGuaranteeFired() || !isRawFood(item.toMCItemStack())) {
            return;
        }
        if (!rawFoodLootQuestActive(flag)) {
            return;
        }
        flag.setFirstHunterLootGuaranteeFired(true);
        flag.writeTownData(ca.bradj.questown.mc.Compat.getBlockStoredTagData(flag));
        flag.setChanged();
    }

    static boolean shouldPrepend(@Nullable TownFlagBlockEntity flag) {
        if (flag == null || flag.isFirstHunterLootGuaranteeFired()) {
            return false;
        }
        return rawFoodLootQuestActive(flag);
    }

    /** Any raw meat in {@code #questown:villager_simple_furnace_food_raw} closes the raw-food quest. */
    private static boolean isRawFood(ItemStack stack) {
        return stack.is(TagsInit.Items.VILLAGER_SIMPLE_FURNACE_FOOD_RAW);
    }

    private static boolean rawFoodLootQuestActive(TownFlagBlockEntity flag) {
        QuestsHolder qh = flag.getQuestHandle();
        if (qh == null) {
            return false;
        }
        ResourceLocation wanted = TagsInit.Items.VILLAGER_SIMPLE_FURNACE_FOOD_RAW.location();
        for (AbstractMap.SimpleEntry<MCQuest, ?> entry : qh.getAllQuestsWithRewards()) {
            MCQuest q = entry.getKey();
            if (q.getType() == Quest.QuestType.LOOT
                    && !q.isComplete()
                    && wanted.equals(q.getWantedId())) {
                return true;
            }
        }
        return false;
    }
}
