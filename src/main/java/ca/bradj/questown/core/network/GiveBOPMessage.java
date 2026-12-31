package ca.bradj.questown.core.network;

import ca.bradj.questown.QT;
import ca.bradj.questown.core.init.TilesInit;
import ca.bradj.questown.gui.FlagTabs;
import ca.bradj.questown.gui.TownBlockofProgressMenu;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import net.minecraft.core.BlockPos;
import ca.bradj.questown.loader.Channel;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

public record GiveBOPMessage(BlockPos flagPos) {

    public static void encode(
            GiveBOPMessage msg,
            FriendlyByteBuf buffer
    ) {
        buffer.writeBlockPos(msg.flagPos);
    }

    public static GiveBOPMessage decode(FriendlyByteBuf buffer) {
        BlockPos flagPos = buffer.readBlockPos();
        return new GiveBOPMessage(flagPos);
    }

    public void handle(
            Channel.Context ctx
    ) {
        ctx.enqueueWork(() -> {
            ServerPlayer sender = (ServerPlayer) ctx.sender();
            if (!hasThisFlagsTabOpen(sender)) {
                QT.GUI_LOGGER.warn(
                        "{} asked for a Block of Progress from {} without "
                                + "that flag's tab open. None taken.",
                        sender.getName().getString(), flagPos
                );
                return;
            }
            if (!(sender.serverLevel().getBlockEntity(flagPos)
                    instanceof TownFlagBlockEntity flag)) {
                QT.GUI_LOGGER.error(
                        "No flag at position {}. No Block of Progress taken.",
                        flagPos
                );
                return;
            }
            flag.ejectBlockOfProgress(sender);
            refreshBopTabOrOpenInitialTab(sender, flag);
        });

    }

    private static void refreshBopTabOrOpenInitialTab(
            ServerPlayer sender,
            TownFlagBlockEntity flag
    ) {
        Optional<String> nextTab = FlagTabs.tabAfterTake(
                flag.getBlocksOfProgress(),
                flag.getInfo(),
                flag.shouldPreSelectBopTab(sender)
        );
        if (nextTab.isEmpty()) {
            QuestownNetwork.sendToPlayer(sender, new SyncBopDepositsMessage(
                    flag.getInfo(), flag.depositedBopRootJobs()
            ));
            return;
        }
        flag.menus.showUI(
                sender,
                nextTab.get(),
                flag.getInfo(),
                flag.getBlocksOfProgress()
        );
    }

    private boolean hasThisFlagsTabOpen(ServerPlayer sender) {
        return sender.containerMenu instanceof TownBlockofProgressMenu open
                && open.getFlagInfo().flagPos().equals(flagPos);
    }
}
