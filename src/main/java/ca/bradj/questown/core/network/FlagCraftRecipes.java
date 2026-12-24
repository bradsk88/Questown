package ca.bradj.questown.core.network;

import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import ca.bradj.questown.QT;
import net.minecraft.resources.ResourceLocation;
import ca.bradj.questown.Questown;
import ca.bradj.questown.blocks.TownFlagBlock;
import ca.bradj.questown.core.advancements.RoomTrigger;
import ca.bradj.questown.core.init.AdvancementsInit;
import ca.bradj.questown.mc.Compat;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import ca.bradj.questown.core.init.items.ItemsInit;
import ca.bradj.questown.gui.FlagCraftGates;
import com.google.common.collect.ImmutableList;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.function.Supplier;

/**
 * The flag crafting tab's recipes, in display order. Each output is linked to the flag it was
 * crafted at.
 *
 * @param unlockedByQuest the room quest that shows this row once posted, or null for always
 * @param bopCost         Blocks of Progress taken from the flag, beside the item if there is one; 0 for none
 * @param gatedByRoomNeed shows once a posted room quest needs the output (a room's key block)
 * @param afterOnboarding shows once the town is past onboarding (a cosmetic reward)
 */
public record FlagCraftRecipes(
        Supplier<Ingredient> input,
        Supplier<ItemStack> icon,
        Supplier<Item> output,
        String descKey,
        @Nullable RoomTrigger.Triggers advancement,
        @Nullable ResourceLocation unlockedByQuest,
        int bopCost,
        boolean gatedByRoomNeed,
        boolean afterOnboarding
) {

    public static final int TABLE_BOP_COST = 3;
    public static final int KEY_BLOCK_BOP_COST = 1;

    FlagCraftRecipes(
            Supplier<Ingredient> input,
            Supplier<ItemStack> icon,
            Supplier<Item> output,
            String descKey,
            @Nullable RoomTrigger.Triggers advancement,
            @Nullable ResourceLocation unlockedByQuest
    ) {
        this(input, icon, output, descKey, advancement, unlockedByQuest, 0, false, false);
    }

    // A work table: a crafting table plus Blocks of Progress; it waits, as the key blocks do, for a room that needs it.
    private static FlagCraftRecipes forTable(Supplier<Item> output, String descKey) {
        return new FlagCraftRecipes(() -> Ingredient.of(Items.CRAFTING_TABLE), Items.CRAFTING_TABLE::getDefaultInstance,
                output, descKey, null, null, TABLE_BOP_COST, true, false);
    }

    // One item plus a Block of Progress; the row shows once a posted room quest needs the block.
    private static FlagCraftRecipes forKeyBlock(Supplier<Item> input, Supplier<Item> output, String descKey) {
        return new FlagCraftRecipes(() -> Ingredient.of(input.get()), () -> input.get().getDefaultInstance(),
                output, descKey, null, null, KEY_BLOCK_BOP_COST, true, false);
    }

    // Free, once onboarding is done: the cosmetic blocks are its reward.
    private static FlagCraftRecipes forCosmetic(Supplier<Item> output, String descKey) {
        return new FlagCraftRecipes(() -> Ingredient.EMPTY, () -> ItemStack.EMPTY,
                output, descKey, null, null, 0, false, true);
    }

    public boolean costsBops() {
        return bopCost > 0;
    }

    public boolean costsItem() {
        return !input.get().isEmpty();
    }

    /** Whether the server must check the town before crafting: some gate depends on it. */
    public boolean gated() {
        return unlockedByQuest != null || gatedByRoomNeed || afterOnboarding;
    }

    /**
     * Whether this row shows, given the town's posted quests (open or completed), the
     * ingredients of each posted room quest, and whether the town is past onboarding.
     */
    public boolean shows(
            Collection<ResourceLocation> postedQuests,
            Collection<? extends Collection<Ingredient>> postedRooms,
            boolean pastOnboarding
    ) {
        if (!FlagCraftGates.visible(unlockedByQuest, postedQuests)) {
            return false;
        }
        if (!FlagCraftGates.visibleAfterOnboarding(afterOnboarding, pastOnboarding)) {
            return false;
        }
        return !gatedByRoomNeed || FlagCraftGates.neededByRoom(new ItemStack(output.get()), postedRooms);
    }

    public static final ResourceLocation MINESHAFT_QUEST = Questown.ResourceLocation("block_room/block.questown.mineshaft");
    public static final ResourceLocation FISHING_STATION_QUEST = Questown.ResourceLocation("block_room/block.questown.fishing_station");

    public static final ImmutableList<FlagCraftRecipes> ALL = ImmutableList.of(
            new FlagCraftRecipes(() -> Ingredient.of(Items.STICK), Items.STICK::getDefaultInstance,
                    ItemsInit.TOWN_WAND::get, "menu.flag_crafting.wand_desc", RoomTrigger.Triggers.WandGet, null),
            new FlagCraftRecipes(() -> Ingredient.of(ItemTags.WOODEN_PRESSURE_PLATES), Items.OAK_PRESSURE_PLATE::getDefaultInstance,
                    ItemsInit.WELCOME_MAT_BLOCK::get, "menu.flag_crafting.mat_desc", null, null),
            new FlagCraftRecipes(() -> Ingredient.of(ItemTags.SIGNS), Items.OAK_SIGN::getDefaultInstance,
                    ItemsInit.JOB_BOARD_BLOCK::get, "menu.flag_crafting.board_desc", null, null),
            new FlagCraftRecipes(() -> Ingredient.of(Items.STONE_STAIRS), Items.STONE_STAIRS::getDefaultInstance,
                    ItemsInit.MINESHAFT_BLOCK::get, "menu.flag_crafting.mineshaft_desc", null, MINESHAFT_QUEST),
            new FlagCraftRecipes(() -> Ingredient.of(Items.FISHING_ROD), Items.FISHING_ROD::getDefaultInstance,
                    ItemsInit.FISHING_STATION_BLOCK::get, "menu.flag_crafting.fishing_station_desc", null, FISHING_STATION_QUEST),
            forKeyBlock(() -> Items.FURNACE, ItemsInit.BREAD_OVEN_BLOCK::get, "menu.flag_crafting.bread_oven_desc"),
            forKeyBlock(() -> Items.CAMPFIRE, ItemsInit.SMALL_SOUP_POT_BLOCK::get, "menu.flag_crafting.soup_pot_small_desc"),
            forKeyBlock(ItemsInit.SMALL_SOUP_POT_BLOCK::get, ItemsInit.SOUP_POT_BLOCK::get, "menu.flag_crafting.soup_pot_desc"),
            forKeyBlock(() -> Items.BOWL, ItemsInit.BOWL_RACK_BLOCK::get, "menu.flag_crafting.bowl_rack_desc"),
            forKeyBlock(() -> Items.ITEM_FRAME, ItemsInit.FOOD_DISPLAY_BLOCK::get, "menu.flag_crafting.food_display_desc"),
            forKeyBlock(() -> Items.COMPOSTER, ItemsInit.SEED_BIN_BLOCK::get, "menu.flag_crafting.seed_bin_desc"),
            forKeyBlock(() -> Items.STONE_PICKAXE, ItemsInit.ORE_PROCESSING_BLOCK::get, "menu.flag_crafting.ore_processing_desc"),
            forTable(ItemsInit.ARMORERS_TABLE_BLOCK::get, "menu.flag_crafting.armorers_table_desc"),
            forTable(ItemsInit.BLACKSMITHS_TABLE_BLOCK::get, "menu.flag_crafting.blacksmiths_table_desc"),
            forCosmetic(ItemsInit.SEATING_MARKER_BLOCK::get, "menu.flag_crafting.seating_marker_desc")
    );

    /** Takes the costs (an item from the player, BOPs from the flag) and gives the output, linked to this flag. */
    public void craft(ServerPlayer player, BlockPos flagPos) {
        // Find the item before taking BOPs, so a missing item costs nothing.
        int slot = -1;
        if (costsItem()) {
            slot = findMatching(player, input().get());
            if (slot < 0) {
                QT.GUI_LOGGER.warn("Player {} tried to flag-craft but lacks the input item", player.getName().getString());
                return;
            }
        }
        if (costsBops()) {
            if (!(player.getLevel().getBlockEntity(flagPos) instanceof TownFlagBlockEntity flag)
                    || !flag.takeBops(bopCost())) {
                player.sendSystemMessage(bopCost() == 1
                        ? Compat.translatable("message.flag_crafting.not_enough_bop")
                        : Compat.translatable("message.flag_crafting.not_enough_bops", bopCost()));
                return;
            }
        }
        if (slot >= 0) {
            player.getInventory().getItem(slot).shrink(1);
        }
        // Link the output to this flag.
        ItemStack crafted = new ItemStack(output().get());
        TownFlagBlock.StoreParentOnNBT(crafted, flagPos);
        giveAndNotify(player, crafted);
        if (advancement() != null) {
            AdvancementsInit.ROOM_TRIGGER.trigger(player, advancement());
        }
    }

    // A full inventory drops the rest at the player's feet, so the "Created X" message is true.
    private static void giveAndNotify(ServerPlayer player, ItemStack crafted) {
        // Read the name first: add() empties the stack.
        Component itemName = crafted.getHoverName();
        if (!player.getInventory().add(crafted)) {
            player.drop(crafted, false);
        }
        player.sendSystemMessage(Compat.translatable("message.flag_crafting.created", itemName));
    }

    private static int findMatching(ServerPlayer player, Ingredient required) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (required.test(player.getInventory().getItem(i))) {
                return i;
            }
        }
        return -1;
    }
}
