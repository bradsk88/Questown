package ca.bradj.questown.jobs.declarative;
import ca.bradj.questown.loader.Loader;
import ca.bradj.questown.QT;

import ca.bradj.questown.blocks.ExtractedItemAware;
import ca.bradj.questown.blocks.InsertedItemAware;
import ca.bradj.questown.core.advancements.VisitorTrigger;
import ca.bradj.questown.core.init.AdvancementsInit;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.jobs.*;
import ca.bradj.questown.jobs.production.ProductionStatus;
import ca.bradj.questown.logic.PredicateCollection;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mc.Util;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity;
import ca.bradj.questown.town.Claim;
import ca.bradj.questown.town.PoseInPlace;
import ca.bradj.questown.town.interfaces.ImmutableWorkStateContainer;
import ca.bradj.questown.town.workstatus.State;
import ca.bradj.questown.world.MinecraftWorldAccess;
import ca.bradj.roomrecipes.adapter.RoomRecipeMatch;
import ca.bradj.roomrecipes.serialization.MCRoom;
import com.google.common.collect.ImmutableList;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

public class RealtimeWorldInteraction extends
        AbstractWorldInteraction<MCExtra, BlockPos, MCTownItem, MCHeldItem, Boolean> {

    private final BiFunction<MCExtra, NeedsRegistrations.Need, String> getUnmetNeed;
    private final Supplier<String> jobRoom;
    private final Function<MCExtra, BlockPos> townFlagPos;
    private int soundTicksLeft;
    private static final java.util.Set<net.minecraft.resources.ResourceLocation> MISSING_SOUNDS_WARNED =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    private final ProductionJournal<MCTownItem, MCHeldItem> journal;
    private final ResultGenerator<MCHeldItem> resultGenerator;
    private final @Nullable SoundInfo sound;

    public RealtimeWorldInteraction(
            Function<MCExtra, BlockPos> townFlagPos,
            ProductionJournal<MCTownItem, MCHeldItem> journal,
            int maxState,
            DeclarativeJobChecks<MCExtra, MCHeldItem, MCTownItem, RoomRecipeMatch<MCRoom>, BlockPos> checks,
            Map<ProductionStatus, Collection<String>> specialRules,
            ResultGenerator<MCHeldItem> resultGenerator,
            Function<MCExtra, Claim> claimSpots,
            BiFunction<MCExtra, NeedsRegistrations.Need, String> getUnmetNeed,
            Supplier<String> jobRoom,
            int interval,
            @Nullable SoundInfo sound
    ) {
        super(
                journal.getJobId(), -1,
                // Not used by this implementation
                interval, maxState, checks, claimSpots, specialRules
        );
        this.getUnmetNeed = getUnmetNeed;
        this.jobRoom = jobRoom;
        this.journal = journal;
        this.resultGenerator = resultGenerator;
        this.sound = sound;
        super.addItemInsertionListener((extra, bp, item) -> {
            Block block = extra.town().getServerLevel().getBlockState(bp).getBlock();
            if (block instanceof InsertedItemAware iia) {
                iia.handleInsertedItem(extra, bp, item);
            }
        });
        super.addItemExtractionListener((extra, bp) -> {
            Block block = extra.town().getServerLevel().getBlockState(bp).getBlock();
            if (block instanceof ExtractedItemAware iia) {
                iia.handleExtractedItem(extra, bp);
            }
        });
        this.townFlagPos = townFlagPos;
    }

    @Override
    protected int getWorkSpeedOf10(MCExtra mcExtra) {
        return Math.max(mcExtra.town().getVillagerHandle().getWorkSpeed(mcExtra.entity().getUUID()), 1);
    }

    @Override
    protected int getAffectedTime(
            MCExtra mcExtra,
            Integer timeToAugment
    ) {
        return mcExtra.town().getVillagerHandle().getAffectedTime(mcExtra.entity().getUUID(), timeToAugment);
    }

    @Override
    protected Boolean setHeldItem(
            MCExtra uxtra,
            Boolean tuwn,
            int villagerIndex,
            int itemIndex,
            MCHeldItem item
    ) {
        journal.setItem(itemIndex, item);
        return true;
    }

    @Override
    protected Boolean degradeTool(
            MCExtra mcExtra,
            Boolean tuwn,
            PredicateCollection<MCTownItem, ?> toolCheck
    ) {
        Optional<MCHeldItem> foundTool = journal.getItems().stream().filter(v -> toolCheck.test(v.get())).findFirst();
        if (foundTool.isPresent()) {
            int idx = journal.getItems().indexOf(foundTool.get());
            ItemStack is = foundTool.get().get().toQTItemStack();
            is.hurtAndBreak(
                    1,
                    mcExtra.entity().level().getRandom(),
                    mcExtra.entity(),
                    () -> {}
            );
            journal.setItem(idx, MCHeldItem.fromMCItemStack(is));
            return true;
        }
        return null;
    }

    @Override
    protected ImmutableWorkStateContainer<BlockPos, Boolean> getWorkStatuses(
            MCExtra extra
    ) {
        return extra.work();
    }

    @Override
    protected void rememberMaxState(
            MCExtra extra,
            BlockPos jobBlock,
            int maxState
    ) {
        extra.work().rememberMaxState(jobBlock, maxState);
    }

    @Override
    protected ArrayList<WorkPosition<BlockPos>> orderSpots(
            MCExtra extra,
            Collection<WorkPosition<BlockPos>> workSpots
    ) {
        ServerLevel level = getServerLevel(extra);
        return PreChooseWorkSpotHook.sort(
                super.orderSpots(extra, workSpots),
                allRules(),
                level == null ? null : MinecraftWorldAccess.silent(level)
        );
    }

    @Override
    protected @Nullable ServerLevel getServerLevel(MCExtra extra) {
        return extra.town().getServerLevel();
    }

    @Override
    protected WorkOutput<Boolean, WorkPosition<BlockPos>> getWithSurfaceInteractionPos(
            MCExtra mcExtra,
            WorkOutput<Boolean, WorkPosition<BlockPos>> v
    ) {
        return Util.workWithSurfaceInteractionPos(getServerLevel(mcExtra), v);
    }

    @Override
    protected Collection<MCHeldItem> getHeldItems(
            MCExtra mcExtra,
            int villagerIndex
    ) {
        return journal.getItems();
    }

    @Override
    protected Boolean setJobBlockState(
            @NotNull MCExtra inputs,
            Boolean ts,
            BlockPos position,
            State state
    ) {
        inputs.work().setJobBlockState(position, state);
        return true;
    }

    @Override
    protected boolean isMulti(MCTownItem mcTownItem) {
        return mcTownItem.toQTItemStack().getCount() > 1;
    }

    @Override
    protected Boolean getTown(MCExtra inputs) {
        return true; // TODO: Is this right?
    }

    @Override
    protected Iterable<MCHeldItem> getResults(
            MCExtra inputs,
            Collection<MCHeldItem> mcHeldItems
    ) {
        ServerLevel level = inputs.town().getServerLevel();
        return PostGenerateResultsHook.run(
                extractionRules(),
                resolveFlagFromTown(inputs),
                level,
                resultGenerator.generate(level, mcHeldItems),
                resultGenerator.trip(level, mcHeldItems),
                () -> resultGenerator.generate(level, mcHeldItems)
        );
    }

    private static ca.bradj.questown.town.entity.TownFlagBlockEntity resolveFlagFromTown(MCExtra inputs) {
        if (inputs.town() instanceof ca.bradj.questown.town.entity.TownFlagBlockEntity flag) {
            return flag;
        }
        return flagBlockEntityAt(
                inputs.town().getServerLevel(),
                inputs.town().getTownFlagBasePos()
        );
    }

    @Override
    protected boolean canInsertItem(
            MCExtra mcExtra,
            MCHeldItem item,
            BlockPos bp
    ) {
        return mcExtra.work().canInsertItem(item, bp);
    }

    @Override
    public @Nullable WorkOutput<Boolean, WorkPosition<BlockPos>> tryWorking(
            MCExtra mcExtra,
            WorkPosition<BlockPos> workSpot
    ) {
        @Nullable WorkOutput<@Nullable Boolean, WorkPosition<BlockPos>> o = super.tryWorking(mcExtra, workSpot);
        if (o != null && o.town() != null && o.town()) {
            playSound(mcExtra, o.spot().jobBlock());
            mcExtra.entity().swing(InteractionHand.MAIN_HAND);
        }
        return o;
    }

    @Override
    protected WorkedSpot<BlockPos> getCurWorkedSpot(
            MCExtra mcExtra,
            Boolean stateSource,
            BlockPos workSpot
    ) {
        State jobBlockState = getJobBlockState(mcExtra, workSpot);
        return new WorkedSpot<>(workSpot, Util.withFallbackForNullInput(jobBlockState, State::processingState, 0));
    }

    private void playSound(
            MCExtra mcExtra,
            BlockPos pos
    ) {
        if (sound == null) {
            return;
        }
        @Nullable SoundEvent s = Loader.soundFromId(sound.sound());
        if (s == null) {
            // An unknown sound id would play as null and crash the server.
            if (MISSING_SOUNDS_WARNED.add(sound.sound())) {
                QT.JOB_LOGGER.warn("Job sound {} is not a registered sound event; skipping it", sound.sound());
            }
            return;
        }
        int dieRoll = mcExtra.town().getServerLevel().getRandom().nextInt(100);
        int chance = sound.chance() == null ? 10 : sound.chance();
        if (dieRoll < chance) {
            this.soundTicksLeft = (sound.duration() == null ? 5 : sound.duration());
        }
        if (Math.max(this.soundTicksLeft--, 0) > 0) {
            Compat.playNeutralSound(mcExtra.town().getServerLevel(), pos, s);
        }
    }

    @Override
    protected boolean isEntityClose(
            MCExtra extra,
            BlockPos position
    ) {
        return Jobs.isCloseTo(extra.entity().blockPosition(), position);
    }

    @Override
    protected boolean isReady(MCExtra extra) {
        return extra.town() != null && extra.town().getServerLevel() != null;
    }

    @Override
    public boolean tryGrabbingInsertedSupplies(
            MCExtra mcExtra
    ) {
        VisitorMobEntity.WorkToUndo wtu = mcExtra.entity().getWorkToUndo();
        boolean res;
        if (wtu == null) {
            res = true;
        } else {
            mcExtra.entity().clearWorkToUndo();
            res = tryGiveItems(mcExtra, wtu.itemsInserted(), wtu.pos());
        }
        return res;
    }


    @Override
    public int timesInserted(MCExtra mcExtra) {
        VisitorMobEntity.WorkToUndo workToUndo = mcExtra.entity().getWorkToUndo();
        return workToUndo == null ? 0 : workToUndo.itemsInserted().size();
    }

    @Override
    protected void registerUnmetNeed(
            MCExtra mcExtra,
            NeedsRegistrations.Need need
    ) {
        ServerLevel serverLevel = mcExtra.town().getServerLevel();
        if (serverLevel == null) {
            throw new UnsupportedOperationException("Cannot run without server level");
        }
        String apply = getUnmetNeed.apply(mcExtra, need);
        if (apply == null) {
            return;
        }
        mcExtra.town().getEconomicsHandle()
               .registerUnmetNeed(Util.getTick(serverLevel), mcExtra.entity().getUUID(), apply);
    }

    @Override
    protected void registerUnmetRoom(
            MCExtra mcExtra
    ) {
        ServerLevel serverLevel = mcExtra.town().getServerLevel();
        if (serverLevel == null) {
            throw new UnsupportedOperationException("Cannot run without server level");
        }
        mcExtra.town().getEconomicsHandle()
               .registerUnmetRoom(Util.getTick(serverLevel), mcExtra.entity().getUUID(), jobRoom.get());

    }

    public void clearInsertedSupplies(MCExtra extra) {
        extra.entity().clearWorkToUndo();
    }

    @Override
    protected @Nullable Boolean preExtractHook(
            Boolean didAnything,
            Collection<String> rules,
            MCExtra inputs,
            BlockPos position
    ) {
        VisitorMobEntity.WorkToUndo workToUndo = inputs.entity().getWorkToUndo();
        return PreExtractHook.run(
                didAnything,
                rules,
                new MinecraftWorldAccess(inputs.town().getServerLevel()),
                (in, i, s) -> {
                    inputs.entity().tryGiveItem(i, s);
                    // A product a rule takes is an extraction too.
                    onLootExtracted(inputs, i);
                    return in;
                },
                position,
                last(workToUndo),
                () -> inputs.town().getVillagerHandle().clearPoseRequests(inputs.entity().getUUID()),
                () -> ImmutableList.of(position)
        );
    }

    private Item last(VisitorMobEntity.WorkToUndo workToUndo) {
        if (workToUndo == null) {
            return null;
        }
        ImmutableList<MCHeldItem> ii = workToUndo.itemsInserted();
        if (ii.isEmpty()) {
            return null;
        }
        return ii.get(ii.size() -1).get().get();
    }

    @Override
    protected @Nullable Boolean cycleCompletedHook(
            Boolean aBoolean,
            Collection<String> rules,
            MCExtra inputs
    ) {
        ImmutableList<MCHeldItem> consumed = consumedThisCycle(rules, inputs);
        return CycleCompletedHook.run(aBoolean, rules, consumed, (in, up) -> {
            inputs.town().getVillagerHandle().eat(inputs.entity().getUUID(), up);
            return in;
        });
    }

    private ImmutableList<MCHeldItem> consumedThisCycle(
            Collection<String> rules,
            MCExtra inputs
    ) {
        if (hasNothingToEat(rules, inputs)) {
            QT.JOB_LOGGER.warn(
                    "{} finished a {} cycle that eats its used-up food, but "
                            + "inserted nothing for that job, so it eats nothing",
                    inputs.entity().getUUID(),
                    getJobId()
            );
        }
        return insertedForThisJob(inputs);
    }

    private ImmutableList<MCHeldItem> insertedForThisJob(MCExtra inputs) {
        return VisitorMobEntity.WorkToUndo.insertedFor(
                inputs.entity().getWorkToUndo(),
                getJobId()
        );
    }

    /** True for a job that eats what it used up when the villager used up nothing, or took it back. */
    private boolean hasNothingToEat(
            Collection<String> rules,
            MCExtra inputs
    ) {
        return rules.contains(SpecialRules.EAT_CONSUMED_FOOD)
                && insertedForThisJob(inputs).isEmpty();
    }

    @Override
    protected Boolean postExtractHook(
            Boolean aBoolean,
            Collection<String> rules,
            MCExtra inputs,
            BlockPos position,
            @Nullable MCHeldItem extractedItem
    ) {
        Boolean hooked = PostExtractHook.run(
                aBoolean,
                inputs.town().getTownFlagBasePos(),
                rules,
                new MinecraftWorldAccess(inputs.town().getServerLevel()),
                position,
                (town, itemData) -> {
                    if (extractedItem == null || extractedItem.isEmpty()) {
                        return town;
                    }
                    CompoundTag t = Compat.itemDataTag(extractedItem.get().toMCItemStack());
                    itemData.forEach(t::putInt);
                    return town;
                },
                (in, up) -> {
                    inputs.town().getVillagerHandle().eat(inputs.entity().getUUID(), up);
                    return in;
                },
                (in, effect, durationTicks) -> {
                    if (hasNothingToEat(rules, inputs)) {
                        return in;
                    }
                    long expiry = Util.getTick(inputs.town().getServerLevel()) + durationTicks;
                    inputs.town().getVillagerHandle().applyEffect(effect, expiry, inputs.entity().getUUID());
                    return in;
                },
                extractedItem,
                (in, foundLoot) -> {
                    inputs.town().getKnowledgeHandle().registerFoundLoots(ImmutableList.of(foundLoot));
                    return in;
                }
        );
        return hooked;
    }

    /** Closes matching LOOT quests on a non-empty extraction. */
    @Override
    protected void onLootExtracted(MCExtra inputs, @Nullable MCHeldItem item) {
        if (LootExtractGuard.questCheckFires(
                item != null && !item.isEmpty(),
                hasExtractingProductRule())) {
            inputs.town().getQuestHandle().processLootQuests(item.get());
        }
    }

    @Override
    protected @NotNull Boolean postInsertHook(
            @NotNull Boolean aBoolean,
            Collection<String> rules,
            MCExtra inputs,
            WorkedSpot<BlockPos> position,
            MCHeldItem item,
            RefusableInsert<BlockPos, MCHeldItem> insert
    ) {
        return PostInsertHook.run(
                aBoolean,
                rules,
                new MinecraftWorldAccess(inputs.town().getServerLevel()),
                position,
                item.get().toMCItemStack(),
                (t) -> {
                    inputs.town().getVillagerHandle().clearBlockOfProgress(inputs.entity().getUUID());
                    return true;
                },
                (t) -> refuseInsert(inputs, insert, t),
                inputs.entity().getUUID()
        );
    }

    private Boolean refuseInsert(
            MCExtra inputs,
            RefusableInsert<BlockPos, MCHeldItem> insert,
            Boolean town
    ) {
        inputs.work().setJobBlockState(insert.jobBlock(), State.fresh());
        // Otherwise the villager grabs the item back from the undo record later and it's doubled.
        inputs.entity().forgetInsertedItem(insert.item());
        // The item just left this slot, so there is room; dropping it is the fallback.
        if (!journal.addItemIfSlotAvailable(insert.item())) {
            inputs.entity().spawnAtLocation(insert.item().get().toMCItemStack());
        }
        return town;
    }

    @Override
    protected void preStateChangeHooks(
            @NotNull Boolean ctx,
            Collection<String> rules,
            MCExtra inputs,
            WorkSpot<Integer, BlockPos> position
    ) {
        PreStateChangeHook.run(
                rules,
                pose -> inputs.town().getVillagerHandle().requestPose(
                        inputs.entity().getUUID(),
                        new PoseInPlace(pose, decideSpot(rules, position))
                ),
                jobId -> inputs.town().getVillagerHandle().changeJobForVillager(inputs.entity().getUUID(), jobId, false)
        );
    }

    private static BlockPos decideSpot(
            Collection<String> rules,
            WorkSpot<Integer, BlockPos> position
    ) {
        if (rules.contains(SpecialRules.PREFER_INTERACTION_STAND_ON_TOP)) {
            return position.workPos().jobBlock().above();
        }
        return position.workPos().entityFeetPos();
    }

    @Override
    protected BlockPos getTownPos(MCExtra inputs) {
        return townFlagPos.apply(inputs);
    }

    @Override
    protected void triggerCompletionAdvancement(MCExtra inputs,
                                                BlockPos position
    ) {
        if (ServerJobsRegistry.isSpecialJob(getJobId())) {
            return;
        }
        AdvancementsInit.VISITOR_TRIGGER.triggerFor(
                inputs.town().notificationRecipients(),
                VisitorTrigger.Triggers.FirstJobDone
        );
    }
}
