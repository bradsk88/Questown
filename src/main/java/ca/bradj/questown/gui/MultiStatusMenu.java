package ca.bradj.questown.gui;

import ca.bradj.questown.core.init.MenuTypesInit;
import ca.bradj.questown.core.network.OpenFlagMenuMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.List;

import org.jetbrains.annotations.Nullable;

public class MultiStatusMenu extends AbstractContainerMenu
        implements FlagTabsEmbedding, PassesOnChangeRootTab {


    private static final Collection<String> ENABLED_TABS = FlagTabs.allExcept(OpenFlagMenuMessage.VILLAGERS);
    private final FlagInfo flagInfo;

    public static MultiStatusMenu ForClientSide(
            int windowId,
            Inventory inv,
            FriendlyByteBuf buf
    ) {
        FlagMenus menu = FlagMenus.fromNetwork(windowId, inv.player, buf);
        return menu.villagersMenu;
    }

    // Server side only: re-sends the statuses so work bars move while the tab is open. Null on the client.
    private final @Nullable Runnable resendStatuses;
    private int ticksSinceResend;
    private static final int RESEND_EVERY_TICKS = 20;

    public MultiStatusMenu(
            int windowId,
            FlagInfo flagPos,
            Runnable triggerAdvancement
    ) {
        this(windowId, flagPos, triggerAdvancement, null);
    }

    public MultiStatusMenu(
            int windowId,
            FlagInfo flagPos,
            Runnable triggerAdvancement,
            @Nullable Runnable resendStatuses
    ) {
        this(
                windowId, flagPos, triggerAdvancement, resendStatuses,
                VillagerListBehaviour.DEFAULT
        );
    }

    public final VillagerListBehaviour listBehaviour;

    public MultiStatusMenu(
            int windowId,
            FlagInfo flagPos,
            Runnable triggerAdvancement,
            @Nullable Runnable resendStatuses,
            VillagerListBehaviour listBehaviour
    ) {
        super(MenuTypesInit.MULTI_VILLAGER.get(), windowId);
        this.flagInfo = flagPos;
        this.resendStatuses = resendStatuses;
        this.listBehaviour = listBehaviour;
        triggerAdvancement.run();
    }

    @Override
    public ChangeRootTabBehaviour changeRootTabFor(
            @Nullable BlockPos villagerFlagPos
    ) {
        return listBehaviour.changeRootTab().forVillagerOf(
                flagInfo.flagPos(), villagerFlagPos
        );
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (resendStatuses == null || ++ticksSinceResend < RESEND_EVERY_TICKS) {
            return;
        }
        ticksSinceResend = 0;
        resendStatuses.run();
    }

    @Override
    public ItemStack quickMoveStack(
            Player player,
            int i
    ) {
        return ItemStack.EMPTY;
    }

    public boolean stillValid(Player p_38874_) {
        // TODO: Consider checking distance
        return true;
    }

    @Override
    public Collection<String> getEnabledTabs() {
        if (listBehaviour.tabStrip() == VillagerListBehaviour.TabStrip.FLAG) {
            return ENABLED_TABS;
        }
        return List.of();
    }

    @Override
    public FlagInfo getFlagInfo() {
        return flagInfo;
    }
}
