package ca.bradj.questown.gui;

import net.minecraft.resources.ResourceLocation;

import com.google.common.collect.ImmutableList;

import ca.bradj.questown.core.init.MenuTypesInit;
import ca.bradj.questown.core.network.OpenFlagMenuMessage;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.Collection;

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

    /** Each posted room quest's ingredients, open or completed. */
    private final ImmutableList<ImmutableList<Ingredient>> postedRooms;

    /** The flag's Blocks of Progress when the menu opened. */
    private final int flagBops;

    /** Whether the town was past onboarding when the menu opened: the cosmetic rows show. */
    private final boolean pastOnboarding;

    public FlagCraftingMenu(int windowId, FlagInfo flagInfo) {
        this(windowId, flagInfo, ImmutableList.of(), ImmutableList.of(), 0, false);
    }

    public FlagCraftingMenu(
            int windowId,
            FlagInfo flagInfo,
            Collection<ResourceLocation> postedQuests,
            Collection<? extends Collection<Ingredient>> postedRooms,
            int flagBops,
            boolean pastOnboarding
    ) {
        super(MenuTypesInit.FLAG_CRAFTING.get(), windowId);
        this.flagInfo = flagInfo;
        this.postedQuests = ImmutableList.copyOf(postedQuests);
        this.postedRooms = postedRooms.stream().map(ImmutableList::copyOf).collect(ImmutableList.toImmutableList());
        this.flagBops = flagBops;
        this.pastOnboarding = pastOnboarding;
    }

    public boolean isPastOnboarding() {
        return pastOnboarding;
    }

    public int getFlagBops() {
        return flagBops;
    }

    public ImmutableList<ResourceLocation> getPostedQuests() {
        return postedQuests;
    }

    public ImmutableList<ImmutableList<Ingredient>> getPostedRooms() {
        return postedRooms;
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
