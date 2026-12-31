package ca.bradj.questown.core.network;

import ca.bradj.questown.gui.ClientAccess;
import ca.bradj.questown.gui.FlagTabsEmbedding;
import ca.bradj.questown.gui.TownBlockofProgressMenu;
import ca.bradj.questown.loader.Channel;
import com.google.common.collect.ImmutableList;
import net.minecraft.network.FriendlyByteBuf;

/**
 * The flag's Blocks of Progress after a change, for a Blocks of Progress tab
 * that is already open. Same encoding as
 * {@link TownBlockofProgressMenu#write}.
 */
public record SyncBopDepositsMessage(
        FlagTabsEmbedding.FlagInfo flagInfo,
        ImmutableList<String> bopRootJobs
) implements ClientRunnable {

    public static void encode(
            SyncBopDepositsMessage msg,
            FriendlyByteBuf buffer
    ) {
        TownBlockofProgressMenu.write(buffer, msg.flagInfo, msg.bopRootJobs);
    }

    public static SyncBopDepositsMessage decode(FriendlyByteBuf buffer) {
        TownBlockofProgressMenu.ReadResult r =
                TownBlockofProgressMenu.readWithFlagInfo(buffer);
        return new SyncBopDepositsMessage(r.flagInfo(), r.bopRootJobs());
    }

    public void handle(
            Channel.Context ctx
    ) {
        ToClientMessage.handle(ctx, this);
    }

    @Override
    public void runOnClient() {
        ClientAccess.syncBopDeposits(flagInfo, bopRootJobs);
    }
}
