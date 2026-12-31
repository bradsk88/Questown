package ca.bradj.questown.gui;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

class RootOffersTest {

    static Stream<Arguments> offers() {
        return Stream.of(
                Arguments.of(RootOffers.NONE),
                Arguments.of(new RootOffers(
                        List.of("miner", "baker"), List.of("miner")
                )),
                Arguments.of(new RootOffers(List.of("miner"), List.of()))
        );
    }

    @ParameterizedTest
    @MethodSource("offers")
    void readsBackWhatWasWritten(RootOffers written) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        written.write(buf);

        Assertions.assertEquals(written, RootOffers.read(buf));
        Assertions.assertEquals(0, buf.readableBytes());
    }

    @Test
    void keepsItsOwnCopyOfTheRoots() {
        List<String> discovered = new ArrayList<>(List.of("miner"));
        List<String> startingNow = new ArrayList<>(List.of("hunter"));
        RootOffers offers = new RootOffers(discovered, startingNow);

        discovered.add("crafter");
        startingNow.add("cook");

        Assertions.assertEquals(List.of("miner"), offers.discoveredAtSchool());
        Assertions.assertEquals(List.of("hunter"), offers.startingNow());
    }
}
