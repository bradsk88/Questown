package ca.bradj.questown.mobs.visitor;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** A villager asleep in a bed marks it occupied, so a player can't sleep in it too. */
class BedOccupiedTest {

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void vanillaBed_isMarkedOccupied() {
        BlockState bed = Blocks.RED_BED.defaultBlockState();
        Assertions.assertFalse(bed.getValue(BedBlock.OCCUPIED));

        BlockState occupied = VisitorMobEntity.asOccupied(bed);

        Assertions.assertNotNull(occupied);
        Assertions.assertTrue(occupied.getValue(BedBlock.OCCUPIED));
        Assertions.assertEquals(bed.getValue(BedBlock.PART), occupied.getValue(BedBlock.PART));
    }

    @Test
    void notABed_isLeftAlone() {
        Assertions.assertNull(VisitorMobEntity.asOccupied(Blocks.STONE.defaultBlockState()));
    }
}
