package ca.bradj.questown.gui;

import net.minecraft.resources.ResourceLocation;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;

import ca.bradj.questown.core.init.MenuTypesInit;
import ca.bradj.questown.core.network.OpenFlagMenuMessage;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.Collection;
import java.util.Map;

public class FlagCraftingMenu extends AbstractContainerMenu implements FlagTabsEmbedding {
    private static final Collection<String> ENABLED_TABS = FlagTabs.allExcept(OpenFlagMenuMessage.CRAFTING);
    private final FlagInfo flagInfo;

    public static FlagCraftingMenu ForClientSide(
            int windowId,
            Inventory inv,
            FriendlyByteBuf buf
    ) {
        FlagMenus menus = FlagMenus.fromNetwork(windowId, inv.player, buf);
        return menus.craftingMenu;
    }

    /** Ids of the town's posted quests, open or completed. */
    private final ImmutableList<ResourceLocation> postedQuests;

    private final ImmutableMap<ResourceLocation, ImmutableList<Ingredient>>
            postedRoomIngredients;

    /** The flag's Blocks of Progress when the menu opened. */
    private final int flagBops;

    public FlagCraftingMenu(int windowId, FlagInfo flagInfo) {
        this(windowId, flagInfo, ImmutableList.of(), ImmutableMap.of(), 0);
    }

    public FlagCraftingMenu(
            int windowId,
            FlagInfo flagInfo,
            Collection<ResourceLocation> postedQuests,
            Map<ResourceLocation, ? extends Collection<Ingredient>> postedRooms,
            int flagBops
    ) {
        super(MenuTypesInit.FLAG_CRAFTING.get(), windowId);
        this.flagInfo = flagInfo;
        this.postedQuests = ImmutableList.copyOf(postedQuests);
        this.postedRoomIngredients = postedRooms.entrySet().stream()
                .collect(ImmutableMap.toImmutableMap(
                        Map.Entry::getKey,
                        e -> ImmutableList.copyOf(e.getValue())
                ));
        this.flagBops = flagBops;
    }

    public int getFlagBops() {
        return flagBops;
    }

    public ImmutableList<ResourceLocation> getPostedQuests() {
        return postedQuests;
    }

    public ImmutableMap<ResourceLocation, ImmutableList<Ingredient>>
    getPostedRooms() {
        return postedRoomIngredients;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int i) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public Collection<String> getEnabledTabs() {
        return ENABLED_TABS;
    }

    @Override
    public FlagInfo getFlagInfo() {
        return flagInfo;
    }
}
