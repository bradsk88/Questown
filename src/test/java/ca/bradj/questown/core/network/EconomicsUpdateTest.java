package ca.bradj.questown.core.network;

import ca.bradj.questown.gui.ItemEconomicsData;
import com.google.common.collect.ImmutableList;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class EconomicsUpdateTest {

    @Test
    void theNeededForQuestKeys_roundTripOverTheWire() {
        EconomicsUpdate msg = new EconomicsUpdate(
                ImmutableList.of(new ItemEconomicsData("minecraft:coal", 3)),
                ImmutableList.of(new ItemEconomicsData("minecraft:coal", 1)),
                ImmutableList.of("minecraft:leather", "#minecraft:planks")
        );
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());

        EconomicsUpdate.encode(msg, buf);
        EconomicsUpdate back = EconomicsUpdate.decode(buf);

        Assertions.assertEquals(msg, back);
    }
}
