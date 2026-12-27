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
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A row of the flag's Town Crafting tab, read from {@code data/<ns>/recipes} JSON of type
 * {@code questown:town_crafting}. The crafted item is linked to the flag it was made at.
 */
public final class TownCraftingRecipe implements Recipe<Container> {

    public static final ResourceLocation MINESHAFT_QUEST = Questown.ResourceLocation("block_room/block.questown.mineshaft");

    private final ResourceLocation id;
    private final int order;
    private final Ingredient ingredient;
    private final int blocksOfProgress;
    private final ItemStack result;
    private final @Nullable ResourceLocation unlockedByQuest;
    private final boolean waitsForARoomThatNeedsIt;
    private final @Nullable String hintKey;
    private final @Nullable RoomTrigger.Triggers advancement;

    public TownCraftingRecipe(
            ResourceLocation id,
            int order,
            Ingredient ingredient,
            int blocksOfProgress,
            ItemStack result,
            @Nullable ResourceLocation unlockedByQuest,
            boolean waitsForARoomThatNeedsIt,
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
        this.hintKey = hintKey;
        this.advancement = advancement;
    }

    public static List<TownCraftingRecipe> all(RecipeManager rm) {
        return RecipeRef.recipesOf(rm, TownCraftingInit.TYPE.get())
                        .stream()
                        .sorted(Comparator.comparingInt(TownCraftingRecipe::order).thenComparing(r -> r.getId().toString()))
                        .toList();
    }

    public static Optional<TownCraftingRecipe> byId(RecipeManager rm, ResourceLocation id) {
        return RecipeRef.recipeById(rm, TownCraftingInit.TYPE.get(), id);
    }

    public int order() {
        return order;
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

    public boolean hasGate() {
        return unlockedByQuest != null || waitsForARoomThatNeedsIt;
    }

    public boolean shows(
            Collection<ResourceLocation> postedQuests,
            Map<ResourceLocation, ? extends Collection<Ingredient>> postedRooms
    ) {
        if (!FlagCraftGates.visible(unlockedByQuest, postedQuests)) {
            return false;
        }
        return !waitsForARoomThatNeedsIt || !roomsNeedingIt(postedRooms).isEmpty();
    }

    public List<ResourceLocation> roomsNeedingIt(Map<ResourceLocation, ? extends Collection<Ingredient>> postedRooms) {
        return FlagCraftGates.roomsNeeding(result, postedRooms);
    }

    public void craft(ServerPlayer player, BlockPos flagPos) {
        int itemSlot = -1;
        if (costsItem()) {
            itemSlot = findMatching(player, ingredient);
            if (itemSlot < 0) {
                QT.GUI_LOGGER.warn("Player {} tried to flag-craft {} but lacks the input item", player.getName().getString(), id);
                return;
            }
        }
        if (costsBops()) {
            if (!(player.getLevel().getBlockEntity(flagPos) instanceof TownFlagBlockEntity flag)
                    || !flag.takeBops(blocksOfProgress)) {
                player.sendSystemMessage(Compat.translatable("message.flag_crafting.not_enough_bops", bopsName(blocksOfProgress)));
                return;
            }
        }
        if (itemSlot >= 0) {
            player.getInventory().getItem(itemSlot).shrink(1);
        }
        ItemStack crafted = result();
        TownFlagBlock.StoreParentOnNBT(crafted, flagPos);
        giveAndNotify(player, crafted);
        if (advancement != null) {
            AdvancementsInit.ROOM_TRIGGER.trigger(player, advancement);
        }
    }

    public static Component bopsName(int count) {
        return count == 1
                ? Compat.translatable("menu.flag_crafting.one_bop")
                : Compat.translatable("menu.flag_crafting.many_bops", count);
    }

    private static void giveAndNotify(ServerPlayer player, ItemStack crafted) {
        Component nameBeforeAddEmptiesTheStack = crafted.getHoverName();
        if (!player.getInventory().add(crafted)) {
            player.drop(crafted, false);
        }
        player.sendSystemMessage(Compat.translatable("message.flag_crafting.created", nameBeforeAddEmptiesTheStack));
    }

    private static int findMatching(ServerPlayer player, Ingredient required) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (required.test(player.getInventory().getItem(i))) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public boolean matches(Container container, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(Container container) {
        return result();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return false;
    }

    @Override
    public ItemStack getResultItem() {
        return result;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public ResourceLocation getId() {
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

    public static final class Serializer implements RecipeSerializer<TownCraftingRecipe> {

        @Override
        public TownCraftingRecipe fromJson(ResourceLocation id, JsonObject json) {
            Ingredient ingredient = json.has("ingredient")
                    ? Ingredient.fromJson(json.get("ingredient"))
                    : Ingredient.EMPTY;
            String quest = GsonHelper.getAsString(json, "unlocked_by_quest", null);
            String advancement = GsonHelper.getAsString(json, "advancement", null);
            return new TownCraftingRecipe(
                    id,
                    GsonHelper.getAsInt(json, "order", 0),
                    ingredient,
                    GsonHelper.getAsInt(json, "blocks_of_progress", 0),
                    ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result")),
                    quest == null ? null : new ResourceLocation(quest),
                    GsonHelper.getAsBoolean(json, "waits_for_a_room_that_needs_it", false),
                    GsonHelper.getAsString(json, "hint", null),
                    advancement == null ? null : RoomTrigger.Triggers.valueOf(advancement)
            );
        }

        @Override
        public TownCraftingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            int order = buf.readInt();
            Ingredient ingredient = Ingredient.fromNetwork(buf);
            int bops = buf.readInt();
            ItemStack result = Compat.readItem(buf);
            ResourceLocation quest = buf.readBoolean() ? buf.readResourceLocation() : null;
            boolean waitsForRoom = buf.readBoolean();
            String hint = buf.readBoolean() ? buf.readUtf() : null;
            RoomTrigger.Triggers advancement = buf.readBoolean() ? buf.readEnum(RoomTrigger.Triggers.class) : null;
            return new TownCraftingRecipe(id, order, ingredient, bops, result, quest, waitsForRoom, hint, advancement);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, TownCraftingRecipe r) {
            buf.writeInt(r.order);
            r.ingredient.toNetwork(buf);
            buf.writeInt(r.blocksOfProgress);
            Compat.writeItem(buf, r.result);
            buf.writeBoolean(r.unlockedByQuest != null);
            if (r.unlockedByQuest != null) {
                buf.writeResourceLocation(r.unlockedByQuest);
            }
            buf.writeBoolean(r.waitsForARoomThatNeedsIt);
            buf.writeBoolean(r.hintKey != null);
            if (r.hintKey != null) {
                buf.writeUtf(r.hintKey);
            }
            buf.writeBoolean(r.advancement != null);
            if (r.advancement != null) {
                buf.writeEnum(r.advancement);
            }
        }
    }
}
