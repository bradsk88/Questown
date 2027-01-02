package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.QT;
import ca.bradj.questown.jobs.*;
import ca.bradj.questown.jobs.production.ProductionStatus;
import ca.bradj.questown.logic.IPredicateCollection;
import ca.bradj.questown.logic.MonoPredicateCollection;
import ca.bradj.questown.logic.PredicateCollection;
import ca.bradj.questown.mc.Util;
import ca.bradj.questown.town.Claim;
import ca.bradj.questown.town.interfaces.ImmutableWorkStateContainer;
import ca.bradj.questown.town.interfaces.WorkStatusHandle;
import ca.bradj.questown.town.workstatus.State;
import ca.bradj.questown.world.TestWorldAccess;
import ca.bradj.roomrecipes.core.space.Position;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;


public class TestWorldInteraction extends
        AbstractWorldInteraction<Void, Position, GathererJournalTest.TestItem, GathererJournalTest.TestItem, Boolean> {

    static final JobID DEFAULT_JOB_ID = new JobID("test", "test");

    private final ValidatedInventoryHandle<GathererJournalTest.TestItem> inventory;
    private Iterable<GathererJournalTest.TestItem> results = ImmutableList.of();
    boolean extracted;
    private final ImmutableWorkStateContainer<Position, Boolean> workStatuses;
    private int degradedTool;
    private boolean inserted;
    private @Nullable TestWorldAccess worldAccess;
    private final int maxState;

    @Override
    public int timesInserted(Void unused) {
        return inserted ? 1 : 0;
    }

    public int degradedTool() {
        return degradedTool;
    }

    public boolean wasExtracted() {
        return extracted;
    }

    public DeclarativeJobChecks<Void, GathererJournalTest.TestItem, GathererJournalTest.TestItem, ?, Position> getChecks() {
        return checks;
    }

    public void clearInsertedSupplies(Void unused) {
        this.inserted = false;
    }

    public TestWorldInteraction(
            int maxState,
            ImmutableMap<Integer, MonoPredicateCollection<GathererJournalTest.TestItem>> toolsRequiredAtStates,
            ImmutableMap<Integer, Integer> workRequiredAtStates,
            ImmutableMap<Integer, MonoPredicateCollection<GathererJournalTest.TestItem>> ingredientsRequiredAtStates,
            ImmutableMap<Integer, Integer> ingredientQuantityRequiredAtStates,
            ImmutableMap<Integer, Integer> timeRequiredAtStates,
            Iterable<GathererJournalTest.TestItem> results,
            ValidatedInventoryHandle<GathererJournalTest.TestItem> inventory,
            ImmutableWorkStateContainer<Position, Boolean> workStatuses,
            Supplier<Claim> claim
    ) {
        this(
                maxState,
                toolsRequiredAtStates,
                workRequiredAtStates,
                ingredientsRequiredAtStates,
                ingredientQuantityRequiredAtStates,
                timeRequiredAtStates,
                inventory,
                workStatuses,
                claim
        );
        this.results = results;
    }

    public TestWorldInteraction(
            int maxState,
            ImmutableMap<Integer, MonoPredicateCollection<GathererJournalTest.TestItem>> toolsRequiredAtStates,
            ImmutableMap<Integer, Integer> workRequiredAtStates,
            ImmutableMap<Integer, MonoPredicateCollection<GathererJournalTest.TestItem>> ingredientsRequiredAtStates,
            ImmutableMap<Integer, Integer> ingredientQuantityRequiredAtStates,
            ImmutableMap<Integer, Integer> timeRequiredAtStates,
            ValidatedInventoryHandle<GathererJournalTest.TestItem> inventory,
            ImmutableWorkStateContainer<Position, Boolean> workStatuses,
            Supplier<Claim> claim
    ) {
        this(
                maxState,
                toolsRequiredAtStates,
                workRequiredAtStates,
                ingredientsRequiredAtStates,
                ingredientQuantityRequiredAtStates,
                timeRequiredAtStates,
                ImmutableList.of(),
                inventory,
                workStatuses,
                claim,
                ImmutableMap.of()
        );
    }

    public TestWorldInteraction(
            int maxState,
            ImmutableMap<Integer, MonoPredicateCollection<GathererJournalTest.TestItem>> toolsRequiredAtStates,
            ImmutableMap<Integer, Integer> workRequiredAtStates,
            ImmutableMap<Integer, MonoPredicateCollection<GathererJournalTest.TestItem>> ingredientsRequiredAtStates,
            ImmutableMap<Integer, Integer> ingredientQuantityRequiredAtStates,
            ImmutableMap<Integer, Integer> timeRequiredAtStates,
            Iterable<GathererJournalTest.TestItem> results,
            ValidatedInventoryHandle<GathererJournalTest.TestItem> inventory,
            ImmutableWorkStateContainer<Position, Boolean> workStatuses,
            Supplier<Claim> claim,
            ImmutableMap<Integer, Collection<String>> specialRulesPerState
    ) {
        this(
                DEFAULT_JOB_ID,
                maxState,
                toolsRequiredAtStates,
                workRequiredAtStates,
                ingredientsRequiredAtStates,
                ingredientQuantityRequiredAtStates,
                timeRequiredAtStates,
                results,
                inventory,
                workStatuses,
                claim,
                specialRulesPerState
        );
    }

    private TestWorldInteraction(
            JobID jobId,
            int maxState,
            ImmutableMap<Integer, MonoPredicateCollection<GathererJournalTest.TestItem>> toolsRequiredAtStates,
            ImmutableMap<Integer, Integer> workRequiredAtStates,
            ImmutableMap<Integer, MonoPredicateCollection<GathererJournalTest.TestItem>> ingredientsRequiredAtStates,
            ImmutableMap<Integer, Integer> ingredientQuantityRequiredAtStates,
            ImmutableMap<Integer, Integer> timeRequiredAtStates,
            Iterable<GathererJournalTest.TestItem> results,
            ValidatedInventoryHandle<GathererJournalTest.TestItem> inventory,
            ImmutableWorkStateContainer<Position, Boolean> workStatuses,
            Supplier<Claim> claim,
            ImmutableMap<Integer, Collection<String>> specialRulesPerState
    ) {
        super(
                jobId,
                -1, // Not used
                0,
                maxState,
                new DeclarativeJobChecks<>(
                        ingredientsRequiredAtStates,
                        ingredientQuantityRequiredAtStates,
                        toolsRequiredAtStates,
                        workRequiredAtStates,
                        timeRequiredAtStates,
                        room -> true,
                        block -> true
                ),
                (v) -> claim.get(),
                convertToProductionStatusKeys(specialRulesPerState, maxState)
        );
        this.maxState = maxState;
        this.workStatuses = workStatuses;
        this.inventory = inventory;
        this.results = results;
    }

    private static ImmutableMap<ProductionStatus, Collection<String>> convertToProductionStatusKeys(
            ImmutableMap<Integer, Collection<String>> specialRulesPerState,
            int maxState
    ) {
        ImmutableMap.Builder<ProductionStatus, Collection<String>> b = ImmutableMap.builder();
        specialRulesPerState.forEach((state, rules) ->
                b.put(ProductionStatus.fromJobBlockStatus(state, maxState), rules)
        );
        return b.build();
    }

    public static TestWorldInteraction forDefinition(
            JobDefinition d,
            ValidatedInventoryHandle<GathererJournalTest.TestItem> inv,
            ImmutableWorkStateContainer<Position, Boolean> workStatuses,
            Supplier<Claim> claims
    ) {
        return forDefinition(d, inv, workStatuses, claims, ImmutableMap.of());
    }

    public static TestWorldInteraction forDefinition(
            JobDefinition d,
            ValidatedInventoryHandle<GathererJournalTest.TestItem> inv,
            ImmutableWorkStateContainer<Position, Boolean> workStatuses,
            Supplier<Claim> claims,
            ImmutableMap<Integer, Collection<String>> specialRulesPerState
    ) {
        return new TestWorldInteraction(
                d.jobId(),
                d.maxState(),
                itemPred(d.toolsRequiredAtStates()),
                d.workRequiredAtStates(),
                itemPred(d.ingredientsRequiredAtStates()),
                d.ingredientQtyRequiredAtStates(),
                d.timeRequiredAtStates(),
                ImmutableList.of(new GathererJournalTest.TestItem(d.result())),
                inv, workStatuses, claims,
                specialRulesPerState
        );
    }

    public static TestWorldInteraction forDefinition(
            JobDefinition d,
            ValidatedInventoryHandle<GathererJournalTest.TestItem> inv,
            ImmutableWorkStateContainer<Position, Boolean> workStatuses,
            Supplier<Claim> claims,
            ImmutableMap<Integer, Collection<String>> specialRulesPerState,
            TestWorldAccess worldAccess
    ) {
        TestWorldInteraction twi = forDefinition(d, inv, workStatuses, claims, specialRulesPerState);
        twi.worldAccess = worldAccess;
        return twi;
    }

    private static ImmutableMap<Integer, MonoPredicateCollection<GathererJournalTest.TestItem>> itemPred(
            ImmutableMap<Integer, String> items
    ) {
        ImmutableMap.Builder<Integer, MonoPredicateCollection<GathererJournalTest.TestItem>> b = ImmutableMap.builder();
        items.forEach((k, v) -> b.put(
                k,
                new MonoPredicateCollection<>(
                        new IPredicateCollection<GathererJournalTest.TestItem>() {
                            @Override
                            public boolean test(GathererJournalTest.TestItem item) {
                                return TestTagResolver.matches(item, v);
                            }

                            @Override
                            public boolean isEmpty() {
                                return false;
                            }

                            @Override
                            public String toString() {
                                return v;
                            }
                        }, "pc defined in itemPred"
                )
        ));
        return b.build();
    }

    @Override
    protected Boolean tryExtractProduct(
            Void unused,
            Position position
    ) {
        extracted = true;
        return super.tryExtractProduct(unused, position);
    }

    @Override
    protected void triggerCompletionAdvancement(
            Void inputs,
            Position position
    ) {
    }

    @Override
    protected void preStateChangeHooks(
            @NotNull Boolean ctx,
            Collection<String> rules,
            Void inputs,
            WorkSpot<Integer, Position> position
    ) {

    }

    @Override
    protected @Nullable Boolean postInsertHook(
            @NotNull Boolean aBoolean,
            Collection<String> rules,
            Void inputs,
            WorkedSpot<Position> position,
            GathererJournalTest.TestItem item,
            RefusableInsert<Position, GathererJournalTest.TestItem> insert
    ) {
        this.inserted = true;
        if (worldAccess != null && !rules.isEmpty()) {
            BlockPos blockPos = new BlockPos(position.workPosition().x, 0, position.workPosition().z);
            ItemStack itemStack = itemStackFromTestItem(item);
            WorkedSpot<BlockPos> bpSpot = new WorkedSpot<>(blockPos, position.state());
            PostInsertHook.run(
                    aBoolean, rules, worldAccess, bpSpot, itemStack,
                    t -> t, t -> t, UUID.randomUUID()
            );
        }
        return null;
    }

    private static ItemStack itemStackFromTestItem(GathererJournalTest.TestItem item) {
        String value = item.value;
        if (value.startsWith("#")) {
            value = value.substring(1);
        }
        ResourceLocation rl = new ResourceLocation(value);
        net.minecraft.world.item.Item mcItem = BuiltInRegistries.ITEM.get(rl);
        if (mcItem == null) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(mcItem);
    }

    @Override
    protected Position getTownPos(Void inputs) {
        return null;
    }

    @Override
    protected @Nullable Boolean preExtractHook(
            Boolean aBoolean,
            Collection<String> rules,
            Void inputs,
            Position position
    ) {
        if (worldAccess != null && !rules.isEmpty()) {
            BlockPos blockPos = new BlockPos(position.x, 0, position.z);
            return PreExtractHook.run(
                    aBoolean, rules, worldAccess,
                    (town, mcHeldItem, strategy) -> {
                        ResourceLocation itemRL = BuiltInRegistries.ITEM.getKey(mcHeldItem.get().get());
                        if (itemRL == null) {
                            return town;
                        }
                        GathererJournalTest.TestItem testItem = new GathererJournalTest.TestItem(itemRL.toString());
                        int slot = 0;
                        for (GathererJournalTest.TestItem existing : inventory.getItems()) {
                            if (existing.isEmpty()) {
                                inventory.set(slot, testItem);
                                return town;
                            }
                            slot++;
                        }
                        return town;
                    },
                    blockPos, null, () -> {},
                    () -> ImmutableList.of(blockPos)
            );
        }
        return null;
    }

    @Override
    protected Boolean postExtractHook(
            Boolean aBoolean,
            Collection<String> rules,
            Void inputs,
            Position position,
            GathererJournalTest.TestItem extractedItem
    ) {
        return null;
    }

    @Override
    protected Boolean cycleCompletedHook(
            Boolean aBoolean,
            Collection<String> rules,
            Void inputs
    ) {
        return null;
    }

    @Override
    protected Boolean setJobBlockState(
            @NotNull Void inputs,
            Boolean ts,
            Position position,
            State fresh
    ) {
        return workStatuses.setJobBlockState(position, fresh);
    }

    @Override
    protected boolean isMulti(GathererJournalTest.TestItem testItem) {
        return false;
    }

    @Override
    protected Boolean getTown(Void inputs) {
        return null;
    }

    @Override
    protected Iterable<GathererJournalTest.TestItem> getResults(
            Void inputs,
            Collection<GathererJournalTest.TestItem> testItems
    ) {
        return results;
    }

    @Override
    protected boolean isEntityClose(
            Void unused,
            Position position
    ) {
        return true;
    }

    @Override
    protected boolean isReady(Void unused) {
        return true;
    }

    @Override
    public boolean tryGrabbingInsertedSupplies(Void mcExtra) {
        return false; // Arbitrary
    }

    @Override
    protected void registerUnmetNeed(
            Void unused,
            NeedsRegistrations.Need ingredientIndex
    ) {

    }

    @Override
    protected void registerUnmetRoom(Void unused) {
    }

    @Override
    protected int getWorkSpeedOf10(Void unused) {
        return 10;
    }

    @Override
    protected int getAffectedTime(
            Void unused,
            Integer nextStepTime
    ) {
        return nextStepTime;
    }

    @Override
    protected Boolean setHeldItem(
            Void uxtra,
            Boolean tuwn,
            int villagerIndex,
            int itemIndex,
            GathererJournalTest.TestItem item
    ) {
        inventory.set(itemIndex, item);
        return true;
    }

    @Override
    protected Boolean degradeTool(
            Void unused,
            @Nullable Boolean tuwn,
            PredicateCollection<GathererJournalTest.TestItem, ?> heldItemBooleanFunction
    ) {
        this.degradedTool++;
        return tuwn;
    }

    @Override
    protected boolean canInsertItem(
            Void unused,
            GathererJournalTest.TestItem item,
            Position bp
    ) {
        return true;
    }

    @Override
    protected ImmutableWorkStateContainer<Position, Boolean> getWorkStatuses(Void unused) {
        return workStatuses;
    }

    @Override
    protected void rememberMaxState(
            Void unused,
            Position jobBlock,
            int maxState
    ) {
        if (workStatuses instanceof WorkStatusHandle<Position, ?> live) {
            live.rememberMaxState(jobBlock, maxState);
        }
    }

    @Override
    protected WorkOutput<Boolean, WorkPosition<Position>> getWithSurfaceInteractionPos(
            Void unused,
            WorkOutput<Boolean, WorkPosition<Position>> v
    ) {
        return v;
    }

    @Override
    protected ArrayList<WorkPosition<Position>> shuffle(
            Void unused,
            Collection<WorkPosition<Position>> workSpots
    ) {
        QT.JOB_LOGGER.error("Shuffling has no effect in unit tests");
        return new ArrayList<>(workSpots);
    }

    @Override
    protected WorkedSpot<Position> getCurWorkedSpot(
            Void unused,
            Boolean stateSource,
            Position workSpot
    ) {
        State stateAfterWork = getJobBlockState(null, workSpot);
        return new WorkedSpot<>(workSpot, Util.withFallbackForNullInput(stateAfterWork, State::processingState, 0));
    }

    @Override
    protected Collection<GathererJournalTest.TestItem> getHeldItems(
            Void unused,
            int villagerIndex
    ) {
        return inventory.getItems();
    }

    @Override
    protected void iterate(
            Iterable<GathererJournalTest.TestItem> newItemsSource,
            Function<GathererJournalTest.TestItem, GathererJournalTest.TestItem> push
    ) {
        newItemsSource.forEach(push::apply);
    }
}
