package ca.bradj.questown.core.network;

import ca.bradj.questown.gui.FlagTabsEmbedding;
import com.google.common.collect.ImmutableList;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SyncBopDepositsMessageTest {

    private static final FlagTabsEmbedding.FlagInfo INFO =
            new FlagTabsEmbedding.FlagInfo(
                    new BlockPos(-2177, 64, -2288),
                    true, true, false, true, false, true, false, true, false
            );

    static List<ImmutableList<String>> depositLists() {
        return List.of(
                ImmutableList.of(),
                ImmutableList.of("farmer"),
                ImmutableList.of("farmer", "", "baker", "")
        );
    }

    @ParameterizedTest
    @MethodSource("depositLists")
    void decodedMessage_equalsTheSentOne_soTheTabShowsWhatTheFlagHolds(
            ImmutableList<String> roots
    ) {
        SyncBopDepositsMessage sent = new SyncBopDepositsMessage(INFO, roots);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());

        SyncBopDepositsMessage.encode(sent, buf);

        assertEquals(sent, SyncBopDepositsMessage.decode(buf));
    }
}
