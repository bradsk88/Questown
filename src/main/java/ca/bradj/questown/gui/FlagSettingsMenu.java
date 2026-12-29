package ca.bradj.questown.gui;

import ca.bradj.questown.core.init.MenuTypesInit;
import ca.bradj.questown.core.network.OpenFlagMenuMessage;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;

/**
 * The flag's Settings tab: this player's notifications, and moving the town.
 */
public class FlagSettingsMenu extends AbstractContainerMenu implements FlagTabsEmbedding {
    private static final Collection<String> ENABLED_TABS = FlagTabs.allExcept(OpenFlagMenuMessage.SETTINGS);
    private final FlagInfo flagInfo;
    private final FlagNotificationSettings notifications;

    public static FlagSettingsMenu ForClientSide(
            int windowId,
            Inventory inv,
            FriendlyByteBuf buf
    ) {
        FlagMenus menus = FlagMenus.fromNetwork(windowId, inv.player, buf);
        return menus.settingsMenu;
    }

    public FlagSettingsMenu(int windowId, FlagInfo flagInfo) {
        // The server never reads the settings: only the client's screen does.
        this(windowId, flagInfo, new FlagNotificationSettings(true, 0));
    }

    FlagSettingsMenu(
            int windowId,
            FlagInfo flagInfo,
            FlagNotificationSettings notifications
    ) {
        super(MenuTypesInit.FLAG_SETTINGS.get(), windowId);
        this.flagInfo = flagInfo;
        this.notifications = notifications;
    }

    FlagNotificationSettings getNotificationSettings() {
        return notifications;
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
