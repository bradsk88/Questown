package ca.bradj.questown.core.network;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.stream.Stream;

class OpenSchoolPickMessageTest {

    private static final BlockPos TOWN = new BlockPos(-2177, 64, -2288);
    private static final BlockPos OTHER_TOWN = new BlockPos(100, 64, 100);

    @Test
    void aRequest_roundTripsOverTheWire() {
        OpenSchoolPickMessage msg = new OpenSchoolPickMessage(
                TOWN, UUID.randomUUID(), false
        );
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());

        OpenSchoolPickMessage.encode(msg, buf);
        OpenSchoolPickMessage back = OpenSchoolPickMessage.decode(buf);

        Assertions.assertEquals(msg, back);
        Assertions.assertEquals(0, buf.readableBytes());
    }

    static Stream<Arguments> requests() {
        return Stream.of(
                Arguments.of(
                        "this town's villager, school stands",
                        TOWN, true, OpenSchoolPickMessage.Check.OPENS
                ),
                Arguments.of(
                        "a town without a school offers no school pick",
                        TOWN, false, OpenSchoolPickMessage.Check.NO_SCHOOL
                ),
                Arguments.of(
                        "one town's school never changes another's villager",
                        OTHER_TOWN, true,
                        OpenSchoolPickMessage.Check.VILLAGER_OF_ANOTHER_TOWN
                ),
                Arguments.of(
                        "a villager the server can't find has no town",
                        null, true,
                        OpenSchoolPickMessage.Check.VILLAGER_OF_ANOTHER_TOWN
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("requests")
    void theServerOpensTheSchoolPickOnlyForItsOwnTownWithASchool(
            String why,
            BlockPos villagerFlagPos,
            boolean townHasSchool,
            OpenSchoolPickMessage.Check expected
    ) {
        Assertions.assertEquals(
                expected,
                OpenSchoolPickMessage.check(
                        TOWN, villagerFlagPos, townHasSchool
                ),
                why
        );
    }
}
