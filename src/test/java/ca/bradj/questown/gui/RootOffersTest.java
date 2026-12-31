package ca.bradj.questown.gui;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.List;

class RootOffersTest {

    private static final RootOffers MINER_DISCOVERED = new RootOffers(
            List.of("miner", "baker"), List.of("miner")
    );

    @Test
    void readsBackWhatWasWritten() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        MINER_DISCOVERED.write(buf);

        Assertions.assertEquals(MINER_DISCOVERED, RootOffers.read(buf));
        Assertions.assertEquals(0, buf.readableBytes());
    }

    @ParameterizedTest
    @CsvSource({
            "STARTERS, gatherer, hunter cook",
            "STARTERS, miner, hunter gatherer cook",
            "DISCOVERED_OR_RANDOM, gatherer, miner baker random",
    })
    void offered_isTheStartersOrTheSchoolButtons(
            RootChoices choices,
            String current,
            String expected
    ) {
        Assertions.assertEquals(
                Arrays.asList(expected.split(" ")),
                MINER_DISCOVERED.offered(choices, current)
        );
    }
}
