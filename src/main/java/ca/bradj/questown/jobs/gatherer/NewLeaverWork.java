package ca.bradj.questown.jobs.gatherer;

import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.jobs.*;
import ca.bradj.questown.jobs.declarative.SoundInfo;
import ca.bradj.questown.jobs.declarative.WorkWorldInteractions;
import ca.bradj.questown.jobs.production.ProductionStatus;
import ca.bradj.questown.town.special.SpecialQuests;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Supplier;

import static ca.bradj.questown.jobs.WorksBehaviour.productionWork;

public class NewLeaverWork {

    public static List<GathererTools.LootTableParameters> getAllParameters() {
        return allParameters;
    }

    protected static final List<GathererTools.LootTableParameters> allParameters = new ArrayList<>();

    public NewLeaverWork(
            GathererTools.LootTableParameters lootTableParams
    ) {
        if (!allParameters.contains(lootTableParams)) {
            throw new IllegalStateException("Descendants of NewLeaveWork must register selves from a static context");
        }
    }

    protected static ImmutableList<String> standardRules() {
        return ImmutableList.of(
                SpecialRules.PRIORITIZE_EXTRACTION,
                // Gatherers cannot "carry more results home" than their inventory can hold
                SpecialRules.NULLIFY_EXCESS_RESULTS,
                SpecialRules.LOG_STATUS_REASONS
        );
    }

    protected static Work asWork(
            JobID id,
            JobID parentId,
            ItemStack icon,
            GathererTools.LootTablePrefix lootTablePrefix,
            ItemStack initialRequest,
            int maxState,
            ImmutableMap<Integer, Supplier<Ingredient>> ingredientsRequiredAtStates,
            ImmutableMap<Integer, Supplier<Integer>> ingredientQtyRequiredAtStates,
            ImmutableMap<Integer, Supplier<Ingredient>> toolsRequiredAtStates,
            ImmutableMap<Integer, Supplier<Integer>> workRequiredAtStates,
            ImmutableMap<Integer, Supplier<Integer>> timeRequiredAtStates,
            ImmutableMap<ProductionStatus, Collection<String>> specialRules,
            BiFunction<ServerLevel, Collection<MCHeldItem>, Iterable<MCHeldItem>> resultGenerator
    ) {
        return productionWork(
                icon,
                id,
                parentId,
                new WorkDescription(
                        t -> t.allKnownGatherItemsFn().apply(lootTablePrefix),
                        sl -> Ingredient.of(initialRequest)
                ),
                SpecialQuests.TOWN_GATE_LOCATION,
                new WorkStates(
                        maxState,
                        ingredientsRequiredAtStates,
                        ingredientQtyRequiredAtStates,
                        toolsRequiredAtStates,
                        workRequiredAtStates,
                        timeRequiredAtStates
                ),
                new WorkWorldInteractions(
                        0,
                        new ResultGenerator<>() {
                            @Override
                            public Iterable<MCHeldItem> generate(
                                    ServerLevel level,
                                    Collection<MCHeldItem> heldItems
                            ) {
                                return resultGenerator.apply(level, heldItems);
                            }

                            @Override
                            public LootTrip trip(
                                    ServerLevel level,
                                    Collection<MCHeldItem> heldItems
                            ) {
                                return Loots.trip(lootTablePrefix, heldItems);
                            }

                            @Override
                            public boolean isResultAlwaysEmpty() {
                                return false;
                            }
                        }
                ),
                new WorkSpecialRules(
                        specialRules,
                        standardRules()
                ),
                new SoundInfo(
                        SoundEvents.ARMOR_EQUIP_LEATHER.value().getLocation(),
                        100,
                        100
                )
        );
    }
}
