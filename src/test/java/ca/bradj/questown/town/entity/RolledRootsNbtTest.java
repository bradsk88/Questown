package ca.bradj.questown.town.entity;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

class RolledRootsNbtTest {

    @Test
    void readsBackTheSavedRootsInOrder() {
        CompoundTag tag = TownFlagTileData.rolledRootsTag(
                List.of("miner", "baker")
        );

        Assertions.assertEquals(
                List.of("miner", "baker"),
                TownFlagTileData.rolledRootsFrom(tag)
        );
    }

    @Test
    void aSaveWithoutRolledRootsReadsAsNone() {
        Assertions.assertEquals(
                List.of(),
                TownFlagTileData.rolledRootsFrom(new CompoundTag())
        );
    }

    @Test
    void rolledRoots_keepEachRootOnceInTheOrderRolled() {
        RolledRoots rolled = new RolledRoots();
        rolled.add("miner");
        rolled.add("baker");
        rolled.add("miner");

        Assertions.assertEquals(
                List.of("miner", "baker"),
                rolled.roots().asList()
        );
    }
}
