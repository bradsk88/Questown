package ca.bradj.questown.integration;

import ca.bradj.questown.Questown;
import ca.bradj.questown._vanilla.VanillaSpecialRules;
import ca.bradj.questown.jobs.SpecialRules;
import ca.bradj.questown.jobs.special.*;
import ca.bradj.questown.town.quests.LootDeliveries;

public final class QuestownSpecialRules {

    /** The mod's own special rules. */
    public static void registerRules() {
        // This is what other mods should do if they want to implement special rules

        // If this rule is enabled for the "extract product" step and the workspot
        // is a full grown crop, the crop will be harvested (using its loot table)
        // and replaced with an age=0 version of the same crop.
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation("harvest_crop"),
                new HarvestCropSpecialRule()
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation("destroy_bush"),
                new DestroyBushSpecialRule()
        );

        // If this rule is enabled for work where one or more items are used,
        // the last inserted will be used in the block before "extract" step of
        // the work is finished. E.g. planting seeds, using bonemeal on crops.
        // If the item cannot be used on the block, it will just be consumed.
        // (Note: the item itself must implement "useOn". If, instead, the
        // BLOCK is responsible for the "use item" behaviour, then this rule
        // won't work. See "compost_at_workspot" for an example implementation
        // for blocks which control the "use item" behaviour)
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation("use_last_inserted_item_on_block"),
                new UseLastInsertedItemOnBlockSpecialRule()
        );

        // If this rule is enabled for a processing state and the workspot is a
        // tillable block, then the block will be tilled before moving to the
        // next processing state.
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation("till_workspot"),
                new TillWorkspotSpecialRule()
        );

        // If this rule is active for the "extract" state, and the workspot is
        // a Minecraft composter block, then the worker will attempt to extract
        // bone meal from the composter, which will also empty the composter.
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation("compost_at_workspot"),
                new CompostAtWorkspotSpecialRule()
        );

        // See description in SpecialRules
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(SpecialRules.LIE_ON_WORKSPOT),
                new LieOnWorkspotSpecialRule()
        );
        // See description in SpecialRules
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(SpecialRules.CLEAR_POSE),
                new ClearPoseSpecialRule()
        );
        // See description in SpecialRules
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(SpecialRules.EAT_CONSUMED_FOOD),
                new EatConsumedFoodSpecialRule(FoodValues::fillOf)
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(SpecialRules.APPLY_COMFORTABLE_EATING),
                new ApplyMoodEffectSpecialRule(
                        ca.bradj.questown.town.MoodEffects.COMFORTABLE_EATING,
                        () -> ca.bradj.questown.core.Config.MOOD_EFFECT_DURATION_ATE_COMFORTABLY.get()
                )
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(SpecialRules.APPLY_UNCOMFORTABLE_EATING),
                new ApplyMoodEffectSpecialRule(
                        ca.bradj.questown.town.MoodEffects.UNCOMFORTABLE_EATING,
                        () -> ca.bradj.questown.core.Config.MOOD_EFFECT_DURATION_ATE_UNCOMFORTABLY.get()
                )
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(SpecialRules.APPLY_ATE_RAW_FOOD),
                new ApplyMoodEffectSpecialRule(
                        ca.bradj.questown.town.MoodEffects.ATE_RAW_FOOD,
                        () -> ca.bradj.questown.core.Config.MOOD_EFFECT_DURATION_ATE_UNCOMFORTABLY.get()
                )
        );
        // TODO: The explorer's scouting rule (SCOUT_LOOT) is not in this line yet. For its implementation see #403.

        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation("switch_to_organizer_fetcher"),
                new SwitchToOrganizerFetcheSpecialRule()
        );

        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation("workspot_from_held_item"),
                new WorkSpotFromHeldItemSpecialRule()
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation("ingredients_from_held_item"),
                new IngredientsFromHeldItemSpecialRule(false)
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation("tools_from_held_item"),
                new IngredientsFromHeldItemSpecialRule(true)
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(SpecialRules.ADD_ITEM_TO_CONTAINER),
                new AddItemToContainerSpecialRule()
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(SpecialRules.DRESS_DISPLAY),
                new DressDisplaySpecialRule()
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(SpecialRules.FIRST_HUNTER_RAW_FOOD),
                new FirstHunterRawFoodRule()
        );
        LootDeliveries.register(FirstHunterRawFoodRule.LOOT_DELIVERY_LISTENER);
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(SpecialRules.PREFER_REQUESTED_LOOT),
                new PreferRequestedLootRule()
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(SpecialRules.CLEAR_BOP_FOR_VILLAGER),
                new ClearBOPSpecialRule()
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation("require_two_free_spots"),
                new RequireTwoFreeSpotsSpecialRule()
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation("associate_item_with_town"),
                new AssociateItemWithTownSpecialRule()
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation("insert_into_slot_0"),
                new InsertIntoSlotSpecialRule(0)
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation("insert_into_slot_1"),
                new InsertIntoSlotSpecialRule(1)
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation("take_from_slot_2"),
                new TakeFromSlotSpecialRule(2, ExtractConversion.VILLAGER_SNACKS)
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(SpecialRules.MARK_SNACK_BATCH),
                new MarkExtractConversionSpecialRule(ExtractConversion.VILLAGER_SNACKS)
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(SpecialRules.RANDOM_SHORT_LIVED_WORKSPOT_PREFER_SOCIAL),
                new RandomShortLivedWorkSpot(true, 100)
        );
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(SpecialRules.RECREATION),
                new RecreationWorkSpot(new RandomShortLivedWorkSpot(true, 100))
        );

        // Warp-interleaved hook: simulates crop growth during
        // time warp. Effects are proportional to tickDelta.
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(
                        SpecialRules.CROP_GROWTH_WARP
                ),
                new GrowCropsWarpRule()
        );

        // Warp-interleaved hook: advances furnace smelting
        // during time warp.
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(
                        SpecialRules.FURNACE_SMELT_WARP
                ),
                new SmeltFurnaceWarpRule()
        );

        // TODO: The arborist and organizer jobs are in questown_job_archive until they have been played; this
        //  rule and the tree-growing warp rule serve them. For their implementation see #407.
        // Moves a requested item into the stock request's chest during a warp.
        SpecialRulesRegistry.registerSpecialRule(
                Questown.ResourceLocation(
                        SpecialRules.RELOCATE_REQUESTED_ITEM_WARP
                ),
                new RelocateRequestedItemWarpRule()
        );

        VanillaSpecialRules.register();
    }
}
