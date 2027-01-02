package ca.bradj.questown.core.network;

import ca.bradj.questown.gui.ItemEconomicsData;
import com.google.common.collect.ImmutableList;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

class EconomicsUpdateTest {

    private static final ImmutableList<ItemEconomicsData> COAL =
            ImmutableList.of(new ItemEconomicsData("minecraft:coal", 3));

    static Stream<Arguments> messages() {
        return Stream.of(
                Arguments.of(
                        "every list filled, so each field keeps its place",
                        new EconomicsUpdate(
                                COAL,
                                ImmutableList.of(
                                        new ItemEconomicsData(
                                                "minecraft:coal", 1
                                        )
                                ),
                                ImmutableList.of(
                                        "minecraft:leather",
                                        "#minecraft:planks"
                                )
                        )
                ),
                Arguments.of(
                        "every list empty, so no field reads another's data",
                        new EconomicsUpdate(
                                ImmutableList.of(), ImmutableList.of(),
                                ImmutableList.of()
                        )
                ),
                Arguments.of(
                        "the villager tab's message sends empty extras",
                        new EconomicsUpdate(COAL)
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("messages")
    void roundTripsOverTheWire(String why, EconomicsUpdate msg) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());

        EconomicsUpdate.encode(msg, buf);
        EconomicsUpdate back = EconomicsUpdate.decode(buf);

        Assertions.assertEquals(msg, back, why);
    }
}
