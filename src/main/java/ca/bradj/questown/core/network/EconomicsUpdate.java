package ca.bradj.questown.core.network;

import ca.bradj.questown.QT;
import ca.bradj.questown.gui.ItemEconomicsData;
import ca.bradj.questown.gui.TownEconomicsScreen;
import ca.bradj.questown.gui.VillagerEconomicsScreen;
import com.google.common.collect.ImmutableList;
import ca.bradj.questown.loader.Channel;
import ca.bradj.questown.loader.Loader;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

public record EconomicsUpdate(
        ImmutableList<ItemEconomicsData> data,
        /** The same, over the past in-game day; empty if not sent. */
        ImmutableList<ItemEconomicsData> recent,
        /** Ingredient keys of the items an open quest waits on. */
        ImmutableList<String> neededForQuest
) {

    public EconomicsUpdate(ImmutableList<ItemEconomicsData> data) {
        this(data, ImmutableList.of(), ImmutableList.of());
    }

    public static void encode(
            EconomicsUpdate msg,
            FriendlyByteBuf buffer
    ) {
        writeItems(buffer, msg.data);
        writeItems(buffer, msg.recent);
        buffer.writeCollection(msg.neededForQuest, FriendlyByteBuf::writeUtf);
    }

    private static void writeItems(FriendlyByteBuf buffer, ImmutableList<ItemEconomicsData> items) {
        buffer.writeCollection(
                items, (b, i) -> {
                    b.writeUtf(i.ingredientKey());
                    b.writeInt(i.timesNeeded());
                }
        );
    }

    public static EconomicsUpdate decode(FriendlyByteBuf buffer) {
        List<ItemEconomicsData> l = buffer.readCollection(ArrayList::new, b -> new ItemEconomicsData(b.readUtf(), b.readInt()));
        List<ItemEconomicsData> r = buffer.readCollection(ArrayList::new, b -> new ItemEconomicsData(b.readUtf(), b.readInt()));
        List<String> needed = buffer.readCollection(
                ArrayList::new, FriendlyByteBuf::readUtf
        );
        return new EconomicsUpdate(
                ImmutableList.copyOf(l), ImmutableList.copyOf(r),
                ImmutableList.copyOf(needed)
        );
    }

    public void handle(
            Channel.Context ctx
    ) {
        ctx.enqueueWork(() -> Loader.runClient(() -> {
            VillagerEconomicsScreen.lastUpdate = this;
            TownEconomicsScreen.lastUpdate = this;
        })).exceptionally(EconomicsUpdate::logError);

    }

    private static Void logError(Throwable ex) {
        String name = EconomicsUpdate.class.getName();
        QT.GUI_LOGGER.error("Failed to send {} data to player", name, ex);
        return null;
    }
}
