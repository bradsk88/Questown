package ca.bradj.questown.mobs.visitor;

import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.gatherer.GathererTools;
import com.google.common.collect.ImmutableList;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** A villager reloaded mid-cycle keeps the items it put into its work spot. */
class WorkToUndoSerializerTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void noWork_writesNothingSoItLoadsWithNothingToUndo() {
        CompoundTag entityTag = new CompoundTag();
        WorkToUndoSerializer.write(entityTag, null);
        assertNull(WorkToUndoSerializer.read(entityTag));
    }

    @Test
    void aVillagerSavedWithoutWork_loadsWithNothingToUndo() {
        assertNull(WorkToUndoSerializer.read(new CompoundTag()));
    }

    @Test
    void work_roundTripsWithEveryInsertedItemAndWhereItWasHunted() {
        MCHeldItem fromHunt = MCHeldItem.fromLootTable(
                MCTownItem.fromMCItemStack(new ItemStack(Items.MUTTON, 1)),
                new GathererTools.LootTablePrefix("jobs/hunter"),
                new ResourceLocation("minecraft", "plains")
        );
        MCHeldItem coal = MCHeldItem.fromMCItemStack(new ItemStack(Items.COAL, 1));
        VisitorMobEntity.WorkToUndo work = new VisitorMobEntity.WorkToUndo(
                new JobID("cook", "snack"),
                new BlockPos(-20, 64, 11),
                ImmutableList.of(fromHunt, coal, coal)
        );
        CompoundTag entityTag = new CompoundTag();

        WorkToUndoSerializer.write(entityTag, work);
        VisitorMobEntity.WorkToUndo back = WorkToUndoSerializer.read(entityTag);

        assertEquals(work, back);
        assertEquals("jobs/hunter", back.itemsInserted().get(0).acquiredViaLootTablePrefix());
        assertEquals("minecraft:plains", back.itemsInserted().get(0).foundInBiome());
    }

    @Test
    void workWithNoItemsInserted_roundTripsAsAnEmptyList() {
        VisitorMobEntity.WorkToUndo work = new VisitorMobEntity.WorkToUndo(
                new JobID("cook", "snack"), new BlockPos(1, 2, 3), ImmutableList.of()
        );
        CompoundTag entityTag = new CompoundTag();

        WorkToUndoSerializer.write(entityTag, work);

        assertEquals(work, WorkToUndoSerializer.read(entityTag));
    }

    @Test
    void savedWorkMissingItsPosition_loadsWithNothingToUndo() {
        CompoundTag entityTag = new CompoundTag();
        WorkToUndoSerializer.write(entityTag, new VisitorMobEntity.WorkToUndo(
                new JobID("cook", "snack"), new BlockPos(1, 2, 3), ImmutableList.of()
        ));
        entityTag.getCompound("work_to_undo").remove("pos");

        assertNull(WorkToUndoSerializer.read(entityTag));
    }
}
