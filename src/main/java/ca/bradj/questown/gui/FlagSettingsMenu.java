package ca.bradj.questown.gui;

import ca.bradj.questown.core.Config;
import ca.bradj.questown.core.init.MenuTypesInit;
import ca.bradj.questown.core.network.OpenFlagMenuMessage;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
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
    private final Notifications notifications;

    /**
     * Whether the viewing player gets this flag's notifications, and how many
     * players the flag notifies.
     */
    public record Notifications(boolean on, int listSize) {
        static final Notifications UNUSED_ON_SERVER =
                new Notifications(true, 0);

        static Notifications read(FriendlyByteBuf buf) {
            return new Notifications(buf.readBoolean(), buf.readVarInt());
        }

        static void write(
                FriendlyByteBuf buf,
                ServerPlayer player,
                BlockPos flagPos
        ) {
            buf.writeBoolean(notifies(player, flagPos));
            buf.writeVarInt(Compat.configGet(Config.FLAG_NOTIFY_PLAYERS).get());
        }

        private static boolean notifies(ServerPlayer player, BlockPos flagPos) {
            return !(player.getLevel().getBlockEntity(flagPos)
                    instanceof TownFlagBlockEntity flag)
                    || flag.notifies(player);
        }
    }

    public static FlagSettingsMenu ForClientSide(
            int windowId,
            Inventory inv,
            FriendlyByteBuf buf
    ) {
        FlagMenus menus = FlagMenus.fromNetwork(windowId, inv.player, buf);
        return menus.settingsMenu;
    }

    public FlagSettingsMenu(int windowId, FlagInfo flagInfo) {
        this(windowId, flagInfo, Notifications.UNUSED_ON_SERVER);
    }

    FlagSettingsMenu(
            int windowId,
            FlagInfo flagInfo,
            Notifications notifications
    ) {
        super(MenuTypesInit.FLAG_SETTINGS.get(), windowId);
        this.flagInfo = flagInfo;
        this.notifications = notifications;
    }

    public Notifications getNotifications() {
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
