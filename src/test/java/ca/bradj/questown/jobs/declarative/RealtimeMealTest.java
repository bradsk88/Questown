package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.integration.SpecialRulesRegistry;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.ResultGenerator;
import ca.bradj.questown.jobs.SpecialRules;
import ca.bradj.questown.jobs.production.ProductionStatus;
import ca.bradj.questown.jobs.special.ApplyMoodEffectSpecialRule;
import ca.bradj.questown.jobs.special.EatConsumedFoodSpecialRule;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity.WorkToUndo;
import ca.bradj.questown.town.interfaces.QuestsHolder;
import ca.bradj.questown.town.interfaces.TownInterface;
import ca.bradj.questown.town.interfaces.VillagerHolder;
import ca.bradj.questown.town.interfaces.WorkStatusHandle;
import ca.bradj.questown.town.workstatus.State;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyLong;

/** A villager's meal in the live game: what finishing it, and giving it up, feed the villager. */
class RealtimeMealTest {

    private static final JobID DINING = new JobID("gatherer", "dining");
    private static final JobID TRIP = new JobID("gatherer", "axe_half");
    private static final BlockPos TABLE = new BlockPos(3, 64, 3);
    private static final int MEAL_DONE = 2;
    private static final float BREAD_FILL = 0.5f;
    private static final UUID VILLAGER = UUID.randomUUID();
    private static final ResourceLocation MOOD = new ResourceLocation("questown", "ate_well");

    private final VillagerHolder villagers = Mockito.mock(VillagerHolder.class);
    private final VisitorMobEntity entity = Mockito.mock(VisitorMobEntity.class);
    private WorkToUndo record;
    private ProductionJournal<MCTownItem, MCHeldItem> journal;
    private RealtimeWorldInteraction diner;
    private MCExtra extra;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        SpecialRulesRegistry.resetForTesting();
        SpecialRulesRegistry.registerSpecialRule(
                new ResourceLocation("questown", SpecialRules.EAT_CONSUMED_FOOD),
                new EatConsumedFoodSpecialRule(stack -> stack.is(Items.BREAD) ? BREAD_FILL : 0f)
        );
        SpecialRulesRegistry.registerSpecialRule(
                new ResourceLocation("questown", SpecialRules.APPLY_COMFORTABLE_EATING),
                new ApplyMoodEffectSpecialRule(MOOD, () -> 100L)
        );
        SpecialRulesRegistry.finalizeForServer();
    }

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        Mockito.when(entity.getUUID()).thenReturn(VILLAGER);
        Mockito.when(entity.getWorkToUndo()).thenAnswer(i -> record);
        Mockito.doAnswer(i -> record = null).when(entity).clearWorkToUndo();

        TownInterface town = Mockito.mock(TownInterface.class);
        Mockito.when(town.getVillagerHandle()).thenReturn(villagers);
        Mockito.when(town.getQuestHandle()).thenReturn(Mockito.mock(QuestsHolder.class));
        Mockito.when(town.getServerLevel()).thenReturn(Mockito.mock(ServerLevel.class));
        Mockito.when(town.getTownFlagBasePos()).thenReturn(BlockPos.ZERO);

        WorkStatusHandle<BlockPos, MCHeldItem> work = Mockito.mock(WorkStatusHandle.class);
        Mockito.when(work.getJobBlockState(TABLE)).thenReturn(State.freshAtState(MEAL_DONE));

        extra = new MCExtra(town, work, entity);
        journal = new ProductionJournal<>(
                DINING, null, 2, MCHeldItem::Air, ProductionStatus.FACTORY
        );
        diner = new RealtimeWorldInteraction(
                e -> BlockPos.ZERO,
                journal,
                MEAL_DONE,
                new DeclarativeJobChecks<>(
                        ImmutableMap.of(), ImmutableMap.of(), ImmutableMap.of(),
                        ImmutableMap.of(), ImmutableMap.of(),
                        room -> true, block -> true
                ),
                ImmutableMap.of(
                        ProductionStatus.EXTRACTING_PRODUCT,
                        ImmutableList.of(
                                SpecialRules.EAT_CONSUMED_FOOD,
                                SpecialRules.APPLY_COMFORTABLE_EATING
                        )
                ),
                ResultGenerator.alwaysEmpty(),
                e -> null,
                (e, need) -> null,
                () -> "dining_room",
                1,
                null
        ) {
            @Override
            protected void iterate(
                    Iterable<MCHeldItem> newItemsSource,
                    Function<MCHeldItem, MCHeldItem> push
            ) {
                newItemsSource.forEach(push::apply);
            }
        };
    }

    @Test
    void aFinishedMeal_feedsTheVillagerAndGivesItsMood() {
        record = tableRecordOf(DINING);

        finishMeal();

        Mockito.verify(villagers).eat(VILLAGER, BREAD_FILL);
        Mockito.verify(villagers).applyEffect(Mockito.eq(MOOD), anyLong(), Mockito.eq(VILLAGER));
    }

    @Test
    void anAbandonedMeal_givesTheFoodBack_withNeitherFullnessNorMood() {
        record = tableRecordOf(DINING);

        assertTrue(diner.tryGrabbingInsertedSupplies(extra));
        diner.tryExtractWithNoItem(extra);

        assertNull(record);
        assertEquals(List.of(bread(), MCHeldItem.Air()), journal.getItems());
        assertNotFed();
    }

    @Test
    void foodPackedForAnotherJob_isNotEatenWhenThisOneFinishes() {
        record = tableRecordOf(TRIP);

        finishMeal();

        assertNotFed();
    }

    private void finishMeal() {
        diner.cycleCompletedHook(true, diner.extractionRules(), extra);
        diner.postExtractHook(extra, true, null);
    }

    private void assertNotFed() {
        Mockito.verify(villagers, Mockito.never()).eat(any(), anyFloat());
        Mockito.verify(villagers, Mockito.never()).applyEffect(any(), any(), any());
    }

    private static WorkToUndo tableRecordOf(JobID job) {
        return new WorkToUndo(job, TABLE, ImmutableList.of(bread()));
    }

    private static MCHeldItem bread() {
        return MCHeldItem.fromTown(Items.BREAD);
    }
}
