package ca.bradj.questown.town.entity;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static ca.bradj.questown.RootsCsv.roots;

class TownFlagTileDataTest {

    @ParameterizedTest
    @CsvSource({
            "miner baker",
            "miner",
            "''",
    })
    void rolledRoots_readBackInTheOrderSaved(String saved) {
        CompoundTag tag = TownFlagTileData.rolledRootsTag(roots(saved));

        Assertions.assertEquals(
                roots(saved), TownFlagTileData.rolledRootsFrom(tag)
        );
    }

    @Test
    void aSaveWithoutRolledRootsReadsAsNone() {
        Assertions.assertEquals(
                List.of(),
                TownFlagTileData.rolledRootsFrom(new CompoundTag())
        );
    }
}
