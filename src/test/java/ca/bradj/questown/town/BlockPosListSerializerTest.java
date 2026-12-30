package ca.bradj.questown.town;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

class BlockPosListSerializerTest {

    private static final String KEY = "markers";

    static Stream<Arguments> positionLists() {
        return Stream.of(
                Arguments.of(
                        "several positions survive in order, because a "
                                + "reload must keep every seat",
                        List.of(
                                new BlockPos(1, 64, -2),
                                new BlockPos(-2172, 64, -2282)
                        )
                ),
                Arguments.of(
                        "an empty list survives, because a town may have "
                                + "no seats yet",
                        List.of()
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("positionLists")
    void roundTrip(String reason, List<BlockPos> positions) {
        CompoundTag saved = BlockPosListSerializer.INSTANCE.serializeNBT(
                positions, KEY
        );

        Assertions.assertEquals(
                positions,
                List.copyOf(BlockPosListSerializer.INSTANCE.deserializeNBT(
                        saved, KEY
                )),
                reason
        );
    }

    @Test
    void aTagWithoutTheKey_isEmpty_becauseOlderSavesLackIt() {
        Assertions.assertEquals(
                List.of(),
                List.copyOf(BlockPosListSerializer.INSTANCE.deserializeNBT(
                        new CompoundTag(), KEY
                ))
        );
    }
}
