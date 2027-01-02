package ca.bradj.questown.gui;

import ca.bradj.questown.core.init.MenuTypesInit;
import ca.bradj.questown.core.network.OpenFlagMenuMessage;
import com.google.common.collect.ImmutableList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;

/** The flag's gift tab: the town's free gift and its claim button. */
public class FlagGiftMenu extends AbstractContainerMenu
        implements FlagTabsEmbedding {
    private static final Collection<String> ENABLED_TABS =
            FlagTabs.allExcept(OpenFlagMenuMessage.GIFT);
    private final FlagInfo flagInfo;
    private final ImmutableList<ItemStack> giftContents;

    public static FlagGiftMenu ForClientSide(
            int windowId,
            Inventory inv,
            FriendlyByteBuf buf
    ) {
        FlagMenus menus = FlagMenus.fromNetwork(windowId, inv.player, buf);
        return menus.giftMenu;
    }

    public FlagGiftMenu(int windowId, FlagInfo flagInfo) {
        this(windowId, flagInfo, ImmutableList.of());
    }

    FlagGiftMenu(
            int windowId,
            FlagInfo flagInfo,
            ImmutableList<ItemStack> giftContents
    ) {
        super(MenuTypesInit.FLAG_GIFT.get(), windowId);
        this.flagInfo = flagInfo;
        this.giftContents = giftContents;
    }

    ImmutableList<ItemStack> getGiftContents() {
        return giftContents;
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
