package ca.bradj.questown.town.crafting;

import ca.bradj.questown.QT;
import ca.bradj.questown.Questown;
import ca.bradj.questown.blocks.TownFlagBlock;
import ca.bradj.questown.core.advancements.RoomTrigger;
import ca.bradj.questown.core.init.AdvancementsInit;
import ca.bradj.questown.core.init.TownCraftingInit;
import ca.bradj.questown.gui.FlagCraftGates;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mc.RecipeRef;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class TownCraftingRecipe implements Recipe<Container> {

    public static final ResourceLocation MINESHAFT_QUEST =
            Questown.ResourceLocation("block_room/block.questown.mineshaft");

    private static final int NO_SLOT = -1;

    private final @Nullable ResourceLocation id;
    private final int order;
    private final Ingredient ingredient;
    private final int blocksOfProgress;
    private final ItemStack result;
    private final @Nullable ResourceLocation unlockedByQuest;
    private final boolean waitsForARoomThatNeedsIt;
    private final boolean pastOnboardingOnly;
    private final @Nullable String hintKey;
    private final @Nullable RoomTrigger.Triggers advancement;

    TownCraftingRecipe(
            @Nullable ResourceLocation id,
            int order,
            Ingredient ingredient,
            int blocksOfProgress,
            ItemStack result,
            @Nullable ResourceLocation unlockedByQuest,
            boolean waitsForARoomThatNeedsIt,
            boolean pastOnboardingOnly,
            @Nullable String hintKey,
            @Nullable RoomTrigger.Triggers advancement
    ) {
        this.id = id;
        this.order = order;
        this.ingredient = ingredient;
        this.blocksOfProgress = blocksOfProgress;
        this.result = result;
        this.unlockedByQuest = unlockedByQuest;
        this.waitsForARoomThatNeedsIt = waitsForARoomThatNeedsIt;
        this.pastOnboardingOnly = pastOnboardingOnly;
        this.hintKey = hintKey;
        this.advancement = advancement;
    }

    public static List<TownCraftingRecipe> all(RecipeManager rm) {
        Comparator<TownCraftingRecipe> tabOrder = Comparator
                .comparingInt((TownCraftingRecipe r) -> r.order)
                .thenComparing(r -> r.id.toString());
        return RecipeRef.pairsOf(rm, TownCraftingInit.TYPE.get())
                        .stream()
                        .map(p -> p.value().withId(p.id()))
                        .sorted(tabOrder)
                        .toList();
    }

    public static Optional<TownCraftingRecipe> byId(
            RecipeManager rm,
            ResourceLocation id
    ) {
        return Optional.ofNullable(RecipeRef.findById(rm, TownCraftingInit.TYPE.get(), id))
                       .map(p -> p.value().withId(p.id()));
    }

    public static Component bopsName(int count) {
        if (count == 1) {
            return Compat.translatable("menu.flag_crafting.one_bop");
        }
        return Compat.translatable("menu.flag_crafting.many_bops", count);
    }

    /** A recipe loaded from data has no id until its holder gives it one. */
    private TownCraftingRecipe withId(ResourceLocation holderId) {
        return new TownCraftingRecipe(
                holderId, order, ingredient, blocksOfProgress, result,
                unlockedByQuest, waitsForARoomThatNeedsIt, pastOnboardingOnly, hintKey, advancement
        );
    }

    public Ingredient ingredient() {
        return ingredient;
    }

    public int blocksOfProgress() {
        return blocksOfProgress;
    }

    public ItemStack result() {
        return result.copy();
    }

    public @Nullable String hintKey() {
        return hintKey;
    }

    public boolean waitsForARoomThatNeedsIt() {
        return waitsForARoomThatNeedsIt;
    }

    boolean pastOnboardingOnly() {
        return pastOnboardingOnly;
    }

    public ItemStack icon() {
        ItemStack[] choices = ingredient.getItems();
        return choices.length == 0 ? ItemStack.EMPTY : choices[0];
    }

    public boolean costsBops() {
        return blocksOfProgress > 0;
    }

    public boolean costsItem() {
        return !ingredient.isEmpty();
    }

    public boolean isFree() {
        return !costsItem() && !costsBops();
    }

    public boolean hasGate() {
        return unlockedByQuest != null
                || waitsForARoomThatNeedsIt
                || pastOnboardingOnly;
    }

    public boolean shows(
            Collection<ResourceLocation> postedQuests,
            Map<ResourceLocation, ? extends Collection<Ingredient>> postedRooms,
            boolean pastOnboarding
    ) {
        if (!FlagCraftGates.visible(unlockedByQuest, postedQuests)) {
            return false;
        }
        if (!FlagCraftGates.visiblePastOnboarding(
                pastOnboardingOnly, pastOnboarding
        )) {
            return false;
        }
        return !waitsForARoomThatNeedsIt
                || !roomsNeedingIt(postedRooms).isEmpty();
    }

    public List<ResourceLocation> roomsNeedingIt(
            Map<ResourceLocation, ? extends Collection<Ingredient>> postedRooms
    ) {
        return FlagCraftGates.roomsNeeding(result, postedRooms);
    }

    public void craft(ServerPlayer player, BlockPos flagPos) {
        Inventory inventory = player.getInventory();
        int itemSlot = costsItem() ? findMatching(inventory) : NO_SLOT;
        if (costsItem() && itemSlot == NO_SLOT) {
            QT.GUI_LOGGER.warn(
                    "{} sent a craft of {} without its input item, though"
                            + " the screen greys that button out",
                    player.getName().getString(), id
            );
            return;
        }
        if (costsBops() && !takeBopsFromFlag(player, flagPos)) {
            return;
        }
        if (itemSlot != NO_SLOT) {
            inventory.getItem(itemSlot).shrink(1);
        }
        giveResultLinkedToFlag(player, flagPos);
    }

    private boolean takeBopsFromFlag(ServerPlayer player, BlockPos flagPos) {
        if (player.serverLevel().getBlockEntity(flagPos)
                instanceof TownFlagBlockEntity flag
                && flag.takeBops(blocksOfProgress)) {
            return true;
        }
        player.sendSystemMessage(Compat.translatable(
                "message.flag_crafting.not_enough_bops",
                bopsName(blocksOfProgress)
        ));
        return false;
    }

    private void giveResultLinkedToFlag(ServerPlayer player, BlockPos flagPos) {
        ItemStack crafted = result();
        TownFlagBlock.StoreParentOnNBT(crafted, flagPos);
        Component nameBeforeAddEmptiesTheStack = crafted.getHoverName();
        if (!player.getInventory().add(crafted)) {
            player.drop(crafted, false);
        }
        player.sendSystemMessage(Compat.translatable(
                "message.flag_crafting.created", nameBeforeAddEmptiesTheStack
        ));
        triggerAdvancementUnlessOptedOut(player, flagPos);
    }

    private void triggerAdvancementUnlessOptedOut(
            ServerPlayer player,
            BlockPos flagPos
    ) {
        if (advancement == null) {
            return;
        }
        if (!(player.serverLevel().getBlockEntity(flagPos)
                instanceof TownFlagBlockEntity flag)) {
            QT.GUI_LOGGER.error(
                    "No flag at position {}. Advancement for {} not granted.",
                    flagPos, id
            );
            return;
        }
        if (flag.hasNotificationsOn(player)) {
            AdvancementsInit.ROOM_TRIGGER.trigger(player, advancement);
        }
    }

    private int findMatching(Inventory inventory) {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (ingredient.test(inventory.getItem(i))) {
                return i;
            }
        }
        return NO_SLOT;
    }

    int order() {
        return order;
    }

    @Nullable ResourceLocation unlockedByQuest() {
        return unlockedByQuest;
    }

    @Nullable RoomTrigger.Triggers advancement() {
        return advancement;
    }

    @Override
    public boolean matches(Container container, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(Container container, HolderLookup.Provider registries) {
        return result();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return false;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    public @Nullable ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return TownCraftingInit.SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return TownCraftingInit.TYPE.get();
    }
}
