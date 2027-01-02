package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.JobBlockScan;

import ca.bradj.questown.QT;
import ca.bradj.questown.Questown;
import ca.bradj.questown.commands.DebugLogArgument;
import ca.bradj.questown.core.Config;
import ca.bradj.questown.core.UtilClean;
import ca.bradj.questown.core.VillagerUUID;
import ca.bradj.questown.core.advancements.TutorialTrigger;
import ca.bradj.questown.core.init.AdvancementsInit;
import ca.bradj.questown.integration.minecraft.*;
import ca.bradj.questown.jobs.*;
import ca.bradj.questown.jobs.declarative.DowntimeWork;
import ca.bradj.questown.jobs.declarative.WarpTickHook;
import ca.bradj.questown.jobs.leaver.ContainerTarget;
import ca.bradj.questown.jobs.requests.BoardRequests;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity;
import ca.bradj.questown.town.FlagWake;
import ca.bradj.questown.town.TownContainers;
import ca.bradj.questown.town.TownState;
import ca.bradj.questown.town.TownVillagerData;
import ca.bradj.questown.town.interfaces.TownInterface;
import ca.bradj.questown.integration.SpecialRulesRegistry;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.world.MinecraftWorldAccess;
import ca.bradj.questown.world.WarpWorldAccess;
import ca.bradj.roomrecipes.adapter.Positions;
import ca.bradj.roomrecipes.logic.InclusiveSpaces;
import ca.bradj.roomrecipes.serialization.MCRoom;
import com.google.common.base.Function;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import ca.bradj.questown.loader.ItemHandler;
import ca.bradj.questown.loader.Loader;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Predicate;
import java.util.function.Supplier;

// This class is NOT encapsulated from MC

public class TownFlagState {

    /**
     * Interface for work-related operations during warp.
     * This bridges to the job registry and town state.
     */
    public interface Work {
        void recomputeNow();

        @Nullable
        ca.bradj.questown.jobs.JobID getRandomFinishableWork(
                ca.bradj.questown.jobs.JobID jobID,
                ca.bradj.questown.core.VillagerUUID vuid,
                ca.bradj.questown.jobs.Signals.DayTime dayTime,
                long ticksElapsed
        );

        java.util.List<ca.bradj.questown.jobs.JobID> getPreselectedJobs(
                ca.bradj.questown.jobs.JobID currentJob,
                ca.bradj.questown.core.VillagerUUID vuid
        );

        long getTotalDuration(
                ca.bradj.questown.jobs.JobID jobID,
                ca.bradj.questown.core.VillagerUUID vuid
        );

        int getWarpTicksPerCycle(
                ca.bradj.questown.jobs.JobID jobID,
                ca.bradj.questown.core.VillagerUUID vuid
        );
    }
    static final String NBT_TIME_WARP_REFERENCE_TICK = String.format("%s_last_tick", Questown.MODID);
    static final String NBT_TOWN_STATE = String.format("%s_town_state", Questown.MODID);
    static final String NBT_VILLAGERS_HIDDEN = String.format("%s_villagers_hidden", Questown.MODID);
    private final TownFlagBlockEntity parent;
    private final FlagWake wake = new FlagWake();
    private final Stack<Function<TownFlagBlockEntity, MCTownState>> townInit = new Stack<>();

    private final Map<BlockPos, Integer> listenedBlocks = new HashMap<>();

    private long ticksSinceContainerScan = 0;
    private final ArrayList<Integer> times = new ArrayList<>();

    public TownFlagState(TownFlagBlockEntity parent) {
        this.parent = parent;
    }

    @Nullable MCTownState captureState() {
        ImmutableList.Builder<TownState.VillagerData<MCHeldItem>> vB = ImmutableList.builder();
        for (LivingEntity entity : parent.getVillagerHandle().entities()) {
            if (entity instanceof VisitorMobEntity) {
                if (!((VisitorMobEntity) entity).isInitialized()) {
                    return null;
                }
                vB.add(captureVillager(parent, (VisitorMobEntity) entity));
            }
        }

        long dayTime = parent.getServerLevel().getDayTime();
        return new MCTownState(
                vB.build(),
                TownContainers.findAllContainersMatching(parent, item -> true).toList(),
                // TODO[Warp]: Store statuses for all villagers
                parent.getWorkStatusHandle(null).getAll(),
                ImmutableMap.of(), // TODO: Store timers from world
                parent.getWelcomeMats(),
                ImmutableList.of(), // TODO: Should we pass in current knowledge?
                UtilClean.mapKeys(parent.villagerHandle.blockOfProgressMap(), VillagerUUID::get),
                dayTime
        );
    }

    static TownState.VillagerData<MCHeldItem> captureVillager(
            TownFlagBlockEntity town,
            VisitorMobEntity entity
    ) {
        Vec3 pos = entity.savedPosition();
        ImmutableSnapshot<MCHeldItem, ?> snapshot = entity.getJobJournalSnapshot();
        return new TownState.VillagerData<>(
                pos.x, pos.y, pos.z, snapshot, entity.getUUID(), entity.getWorkToUndo()
        );
    }

    static MCTownState advanceTime(
            TownFlagBlockEntity e,
            ServerLevel sl,
            @Nullable Long optionalWarpDuration
    ) {
        long dayTime = sl.getDayTime();
        if (e.advancedTimeOnTick == dayTime) { // TODO[Warp]: Plus or minus some ticks?
            e.getDebugLogger(QT.FLAG_LOGGER, DebugLogArgument.TIME_WARP).log("Already advanced time on this tick. Skipping.");
            return null;
        }

        e.advancedTimeOnTick = dayTime;

        MCTownState storedState;
        if (Compat.getBlockStoredTagData(e).contains(NBT_TOWN_STATE)) {
            storedState = TownStateSerializer.INSTANCE.load(
                    Compat.getBlockStoredTagData(e).getCompound(NBT_TOWN_STATE),
                    sl, bp -> e.getWelcomeMats().contains(bp)
            );
            e.getDebugLogger(QT.FLAG_LOGGER, DebugLogArgument.TIME_WARP).log("Loaded state from NBT: {}", storedState);
        } else {
            storedState = new MCTownState(
                    ImmutableList.of(),
                    ImmutableList.of(),
                    ImmutableMap.of(),
                    ImmutableMap.of(),
                    ImmutableList.of(),
                    ImmutableList.of(),
                    ImmutableMap.of(),
                    0
            );
            QT.logBug("NBT had no town state. That's probably a bug. Town state will reset");
        }

        long ticksPassed = dayTime - storedState.worldTimeAtSleep;
        if (optionalWarpDuration != null) {
            ticksPassed = optionalWarpDuration;
        }
        if (ticksPassed <= 0) {
            QT.FLAG_LOGGER.info("Time warp is not applicable");
            return storedState;
        }

        // Villagers work on the working budget; world processes run on the full clock.
        long wallClockTicks = Math.min(ticksPassed, Config.TIME_WARP_MAX_TICKS.get());
        long productiveTicks = Signals.calculateProductiveTicks(dayTime, wallClockTicks);
        Signals.ProductiveWallClockTimeline timeline =
                Signals.buildProductiveWallClockTimeline(dayTime, wallClockTicks);
        if (productiveTicks <= 0) {
            QT.FLAG_LOGGER.info(
                    "Time warp window is all night ({} wall-clock ticks): running passive effects only",
                    wallClockTicks
            );
        }

        // Create Work implementation that bridges to entity methods
        Work w = createWork(e, sl);

        // Room block positions for the warp rules, walls included.
        ImmutableList.Builder<BlockPos> roomPosBuilder = ImmutableList.builder();
        for (MCRoom room : e.roomsHandle.getAllRoomsIncludingMetaAndFarms()) {
            room.getSpaces().stream()
                    .flatMap(space -> InclusiveSpaces.getPositions(space, JobBlockScan.CELLS).stream())
                    .forEach(v -> {
                        BlockPos pos = Positions.ToBlock(v, room.yCoord);
                        roomPosBuilder.add(pos);
                        roomPosBuilder.add(pos.above());
                    });
        }

        // TODO: Consider pre-allocating roomPositions to jobIds based on JobBlock match and passing them in to advance time
        ImmutableList<BlockPos> roomPositions = roomPosBuilder.build();

        ImmutableSet<String> rules = collectGlobalRulesForAllVillagerRoots(storedState);

        WarpWorldAccess warpWorld = new WarpWorldAccess(sl, roomPositions);
        warpWorld.seedFarmSaplings(collectFarmPositions(e));

        MCAdvanceTime.WarpTickCallback<MCTownState> warpCb =
                (town, tick, delta) -> {
                    // Saplings planted in the coming steps record this tick.
                    warpWorld.setCurrentWarpTick(tick);
                    return WarpTickHook.run(
                            rules,
                            warpWorld,
                            town, tick, delta,
                            () -> roomPositions
                    );
                };

        // Delegate to MCAdvanceTime (the testable implementation)
        MCAdvanceTime advancer =
                new MCAdvanceTime(Config.MAX_DOWNTIME_TICKS.get());
        MCAdvanceTime.Result<MCTownState> result = advancer.advanceTime(
                storedState,
                productiveTicks,
                wallClockTicks,
                dayTime,
                timeline::wallClockOffsetAt,
                ImportantTicks.adaptWork(w),
                MCAdvanceTime.createWarperFactory(w, e.getBlockPos(), roomPositions, warpWorld),
                null, // cookResolver - not yet implemented
                warpCb,
                sl,
                job -> DowntimeWork.matches(job),
                Config.MAX_DOWNTIME_TICKS.get(),
                createLogger(e)
        );

        if (result.state() != null) {
            warpWorld.applyTo(sl);
        }

        return result.state();
    }

    private static ImmutableList<BlockPos> collectFarmPositions(TownFlagBlockEntity e) {
        ImmutableList.Builder<BlockPos> farmPosBuilder = ImmutableList.builder();
        for (MCRoom room : e.roomsHandle.getFarms()) {
            room.getSpaces().stream()
                    .flatMap(space -> InclusiveSpaces.getPositions(space, InclusiveSpaces.PositionType.INTERIOR_ONLY).stream())
                    .forEach(v -> {
                        BlockPos pos = Positions.ToBlock(v, room.yCoord);
                        farmPosBuilder.add(pos);
                        farmPosBuilder.add(pos.above());
                    });
        }
        return farmPosBuilder.build();
    }

    private static ImmutableSet<String> collectGlobalRulesForAllVillagerRoots(
            MCTownState storedState
    ) {
        ImmutableSet<String> activeRoots = storedState.villagers.stream()
                .map(v -> v.journal.jobId().rootId())
                .collect(ImmutableSet.toImmutableSet());
        ImmutableSet.Builder<String> ruleIDs = ImmutableSet.builder();
        for (JobID id : Works.ids()) {
            if (!activeRoots.contains(id.rootId())) {
                continue;
            }
            Supplier<ca.bradj.questown.jobs.Work> ws = Works.get(id);
            if (ws != null) {
                ruleIDs.addAll(ws.get().getSpecialGlobalRules());
            }
        }
        return ruleIDs.build();
    }

    /**
     * Creates the Work implementation that bridges to the TownFlagBlockEntity.
     */
    private static Work createWork(TownFlagBlockEntity e, ServerLevel sl) {
        return new Work() {

            @Override
            public void recomputeNow() {
                e.getPossibleWork().recomputeNow();
            }

            @Override
            public @Nullable JobID getRandomFinishableWork(
                    JobID currentJob,
                    VillagerUUID vuid,
                    Signals.DayTime dayTime,
                    long ticksElapsed
            ) {
                BoardRequests requestedResults = e.getWorkHandle().getBoardRequests();
                WorksBehaviour.TownData td = e.getTownData();

                Predicate<JobID> canFit = p -> ServerJobsRegistry.canFit(null, p, dayTime);
                Predicate<JobID> canAlwaysStart = p -> ServerJobsRegistry.canAlwaysStart(null, p);

                List<JobID> possibleWork = e.getPossibleWork().getForWarp(currentJob, vuid);

                // First try to choose from preselected jobs that match a request
                JobID work = TownVillagerData.chooseFromList(
                        canFit,
                        canAlwaysStart,
                        requestedResults,
                        td,
                        possibleWork
                );
                if (work != null) {
                    return work;
                }
                return null;
            }

            @Override
            public List<JobID> getPreselectedJobs(JobID currentJob, VillagerUUID vuid) {
                return e.getPossibleWork().getForWarp(currentJob, vuid);
            }

            @Override
            public long getTotalDuration(JobID jobID, VillagerUUID vuid) {
                return ServerJobsRegistry.getUninitializedJob(jobID, vuid).getJob().getTotalDuration();
            }

            @Override
            public int getWarpTicksPerCycle(JobID jobID, VillagerUUID vuid) {
                return ServerJobsRegistry.getUninitializedJob(jobID, vuid).getJob().getWarpTicksPerCycle();
            }
        };
    }

    /**
     * Creates a WarpLogger that respects the debug logging configuration.
     */
    private static MCAdvanceTime.WarpLogger createLogger(TownFlagBlockEntity e) {
        return new MCAdvanceTime.WarpLogger() {
            @Override
            public void log(String message, Object... args) {
                TownInterface.DebugLogger logger = Config.LOG_WARP_RESULT.get() ?
                        QT.FLAG_LOGGER::info :
                        e.getDebugLogger(QT.FLAG_LOGGER, DebugLogArgument.TIME_WARP);
                logger.log(message, args);
            }

            @Override
            public void logDetail(String message, Object... args) {
                // Use TIME_WARP for detail logs as well
                e.getDebugLogger(QT.FLAG_LOGGER, DebugLogArgument.TIME_WARP).log(message, args);
            }
        };
    }

    /** Grants the XP the warp recorded, once, after the villagers are back. One grant per villager, so a warp levels a villager at most once. */
    private static void grantWarpExperience(TownFlagBlockEntity e, MCTownState state) {
        Map<UUID, Integer> earned = state.recordedExperience();
        if (earned.isEmpty()) {
            return;
        }
        earned.forEach((uuid, xp) -> e.getVillagerHandle().addExperience(uuid, xp));
        QT.FLAG_LOGGER.info("[warp] experience granted: {}", earned);
        state.clearRecordedExperience();
    }

    static void recoverMobs(
            TownFlagBlockEntity e,
            ServerLevel sl
    ) {
        ImmutableList<LivingEntity> entitiesSnapshot = ImmutableList.copyOf(e.getVillagerHandle().entities());
        for (LivingEntity entity : entitiesSnapshot) {
            discardBody(e, entity);
        }

        if (Compat.getBlockStoredTagData(e).contains(NBT_TOWN_STATE)) {
            @NotNull ImmutableList<TownState.VillagerData<MCHeldItem>> villagers = TownStateSerializer.loadVillagers(
                    Compat.getBlockStoredTagData(e).getCompound(NBT_TOWN_STATE)
            );
            for (TownState.VillagerData<MCHeldItem> v : villagers) {
                VisitorMobEntity recovered = new VisitorMobEntity(sl, e);
                recovered.initialize(
                        e,
                        v.uuid,
                        v.xPosition,
                        v.yPosition,
                        v.zPosition,
                        v.journal
                );
                recovered.restoreWorkToUndo(v.workToUndo);
                sl.addFreshEntity(recovered);
                e.getVillagerHandle().register(recovered);
            }
            e.getDebugLogger(QT.FLAG_LOGGER, DebugLogArgument.TIME_WARP).log("Loaded villager state from NBT: {}", villagers);
        }
    }

    private static void discardBody(TownFlagBlockEntity e, LivingEntity entity) {
        e.getVillagerHandle().remove(entity);
        entity.stopSleeping();
        entity.remove(Entity.RemovalReason.DISCARDED);
    }

    /**
     * The flag stopped because no player is near, so the town stops saving. A villager body left in a loaded
     * chunk would keep working, and the warp on return would do that work again from the saved state. So the
     * state is saved now and the bodies are removed; {@link #bringBackHiddenVillagers} respawns them from it.
     * <p>
     * A body with no saved record is left in the world: removing it would lose the villager.
     */
    void hideVillagers(
            TownFlagBlockEntity e,
            CompoundTag flagTag
    ) {
        e.writeTownData(flagTag);
        putStateOnTile(flagTag, e.getUUID(), e.getDebugLogger(QT.FLAG_LOGGER, DebugLogArgument.TOWN_STATE_CHANGES));
        if (!flagTag.contains(NBT_TOWN_STATE)) {
            return;
        }
        ImmutableSet<UUID> saved = TownStateSerializer.loadVillagers(flagTag.getCompound(NBT_TOWN_STATE)).stream()
                .map(v -> v.uuid)
                .collect(ImmutableSet.toImmutableSet());
        int hidden = 0;
        for (LivingEntity entity : ImmutableList.copyOf(e.getVillagerHandle().entities())) {
            if (!saved.contains(entity.getUUID())) {
                QT.FLAG_LOGGER.warn("Villager {} has no saved record, so it stays in the world while the flag is stopped", entity.getUUID());
                continue;
            }
            discardBody(e, entity);
            hidden++;
        }
        flagTag.putBoolean(NBT_VILLAGERS_HIDDEN, true);
        QT.FLAG_LOGGER.info("Hid {} villager(s) while town flag {} is stopped", hidden, e.getUUID());
    }

    static boolean villagersHidden(CompoundTag flagTag) {
        return flagTag.getBoolean(NBT_VILLAGERS_HIDDEN);
    }

    void bringBackHiddenVillagers(
            TownFlagBlockEntity e,
            CompoundTag flagTag,
            ServerLevel sl
    ) {
        if (!villagersHidden(flagTag)) {
            return;
        }
        flagTag.remove(NBT_VILLAGERS_HIDDEN);
        recoverMobs(e, sl);
        QT.FLAG_LOGGER.info("Town flag {} is ticking again: brought back its hidden villagers", e.getUUID());
    }

    /**
     * A saved villager whose chunk hasn't loaded by the time the town wakes is spawned at the gate from its
     * saved record, and the state is saved with it. Its old body is discarded if its chunk loads later.
     * <p>
     * TEMPORARY STOP-GAP until villager data moves into the flag; see LateVillagers.
     */
    private void bringLateVillagersHome(
            TownFlagBlockEntity e,
            CompoundTag flagTag,
            ServerLevel sl
    ) {
        if (!flagTag.contains(NBT_TOWN_STATE)) {
            return;
        }
        ImmutableList<TownState.VillagerData<MCHeldItem>> late = LateVillagers.notLoaded(
                TownStateSerializer.loadVillagers(flagTag.getCompound(NBT_TOWN_STATE)),
                loadedVillagers(e),
                ImmutableSet.copyOf(AbsorbedJournals.absorbed(flagTag))
        );
        Vec3 gate = e.getVisitorJoinPos();
        boolean broughtHome = false;
        for (TownState.VillagerData<MCHeldItem> v : late) {
            broughtHome |= spawnAtGate(e, sl, v, gate);
        }
        if (broughtHome) {
            putStateOnTile(flagTag, e.getUUID(), e.getDebugLogger(QT.FLAG_LOGGER, DebugLogArgument.TOWN_STATE_CHANGES));
        }
    }

    private static ImmutableSet<UUID> loadedVillagers(TownFlagBlockEntity e) {
        return e.getVillagerHandle().entities().stream()
                .filter(v -> !v.isRemoved())
                .map(Entity::getUUID)
                .collect(ImmutableSet.toImmutableSet());
    }

    private static boolean spawnAtGate(
            TownFlagBlockEntity e,
            ServerLevel sl,
            TownState.VillagerData<MCHeldItem> v,
            Vec3 gate
    ) {
        VisitorMobEntity home = new VisitorMobEntity(sl, e);
        home.initialize(e, v.uuid, gate.x, gate.y, gate.z, v.journal);
        home.restoreWorkToUndo(v.workToUndo);
        if (!sl.addFreshEntity(home)) {
            QT.FLAG_LOGGER.warn(
                    "Villager {} has a body in the world that the town never registered, so it stays out of the town state",
                    v.uuid
            );
            return false;
        }
        e.getVillagerHandle().register(home);
        QT.FLAG_LOGGER.info("Villager {} had not loaded when the town woke; brought it home to the gate at {}", v.uuid, gate);
        return true;
    }

    public void load(CompoundTag tag) {
        if (tag.contains(NBT_TOWN_STATE)) {
            CompoundTag stateTag = tag.getCompound(NBT_TOWN_STATE);
            this.townInit.push((e) -> TownStateSerializer.INSTANCE.load(
                    stateTag, e.getServerLevel(), bp -> e.getWelcomeMats().contains(bp)
            ));
        }
    }

    // Returns true if changes detected
    public boolean tick(
            TownFlagBlockEntity e,
            CompoundTag flagTag,
            ServerLevel level
    ) {
        if (!e.isInitialized()) {
            return false;
        }

        long start = System.currentTimeMillis();
        long gt = level.getDayTime();
        if (!flagTag.contains(NBT_TIME_WARP_REFERENCE_TICK)) {
            // A new flag's first tick: start the clock here, rather than warping through the whole world age.
            flagTag.putLong(NBT_TIME_WARP_REFERENCE_TICK, gt);
            wake.onFirstTick(System.currentTimeMillis());
            profileTick(start);
            return false;
        }
        long lastTick = flagTag.getLong(NBT_TIME_WARP_REFERENCE_TICK);
        long timeSinceWake = Math.max(
                0,
                gt - lastTick
        );
        boolean roomsScanned = e.roomsHandle.getRegisteredRooms().hasScannedSinceLoad();
        switch (wake.onTick(timeSinceWake, System.currentTimeMillis(), roomsScanned)) {
            case WAIT_FOR_ROOMS -> {
                profileTick(start);
                return false;
            }
            case ABSENCE -> {
                bringLateVillagersHome(e, flagTag, level);
                // Catch up the daytime only; villagers sleep at night.
                long warpTicks = daytimeTicks(lastTick, gt);
                if (warpTicks > 10) {
                    warp(e, flagTag, level, warpTicks, timeSinceWake);
                } else {
                    flagTag.putLong(NBT_TIME_WARP_REFERENCE_TICK, gt);
                }
                runMissedMorning(e, lastTick, gt, level.getGameTime());
            }
            case TIME_JUMP, KEEP_TIME -> flagTag.putLong(NBT_TIME_WARP_REFERENCE_TICK, gt);
        }

        if (!isDueForContainerScan()) {
            profileTick(start);
            return false;
        }

        Iterator<ContainerTarget<MCContainer, MCTownItem>> matchIter = TownContainers.findAllContainersMatching(
                e,
                item -> true
        ).iterator();

        boolean changes = checkForContainerChanges(e, level, matchIter);
        profileTick(start);

        return changes;
    }

    /** Runs the one morning a flag that wasn't ticking missed, after the catch-up warp. */
    private void runMissedMorning(TownFlagBlockEntity e, long lastTick, long now, long gameTime) {
        if (!ca.bradj.questown.town.MissedMorning.missedDuringAbsence(lastTick, now)) {
            return;
        }
        QT.FLAG_LOGGER.info("Running the morning the town slept through while no player was near (from {} to {})", lastTick, now);
        e.morningTick(gameTime);
    }

    private boolean isDueForContainerScan() {
        ticksSinceContainerScan++;
        if (ticksSinceContainerScan < Config.CONTAINER_SCAN_INTERVAL.get()) {
            return false;
        }
        ticksSinceContainerScan = 0;
        return true;
    }

    MCTownState warp(
            TownFlagBlockEntity e,
            CompoundTag flagTag,
            ServerLevel level,
            long timeSinceWake
    ) {
        return warp(e, flagTag, level, timeSinceWake, timeSinceWake);
    }

    /**
     * @param warpTicks    the ticks of work to simulate
     * @param elapsedTicks the real time passed, for the "while you were away" summary
     */
    MCTownState warp(
            TownFlagBlockEntity e,
            CompoundTag flagTag,
            ServerLevel level,
            long warpTicks,
            long elapsedTicks
    ) {
        long levelDayTime = level.getDayTime();

        // Snapshot container contents before warp for summary
        Map<ResourceLocation, Integer> beforeItems = snapshotContainerItems(e, level);

        MCTownState newState = null;
        try {
            newState = TownFlagState.advanceTime(parent, level, warpTicks);
            if (newState != null) {
                // Apply the LOOT extractions the warp recorded, once.
                for (MCHeldItem extracted : newState.recordedLootExtractions()) {
                    e.getQuestHandle().processLootQuests(extracted.get());
                }
                newState.clearRecordedLootExtractions();
                e.getDebugLogger(QT.FLAG_LOGGER, DebugLogArgument.TIME_WARP).log("Storing state on {}: {}", e.getUUID(), newState);
                Compat.getBlockStoredTagData(e).put(NBT_TOWN_STATE, TownStateSerializer.INSTANCE.store(newState));
                TownFlagState.recoverMobs(parent, level);
                grantWarpExperience(parent, newState);
                TownFlagState.restoreWarpVisuals(level, newState);
                parent.getKnowledgeHandle().registerFoundLoots(newState.knowledge());

                sendWarpSummary(e, level, elapsedTicks, beforeItems);
            }
        } catch (Exception ex) {
            if (Config.CRASH_ON_FAILED_WARP.get()) {
                throw ex;
            }
            QT.FLAG_LOGGER.error("Time warp raised exception", ex);
            QT.FLAG_LOGGER.info("Due to config, continuing as if nothing happened in town while player was away");
        }
        // TODO: Make sure chests get filled/empty
        flagTag.putLong(NBT_TIME_WARP_REFERENCE_TICK, levelDayTime);
        return newState;
    }

    private static void restoreWarpVisuals(ServerLevel level, MCTownState state) {
        ImmutableList<JobPhaseModifier> rules = SpecialRulesRegistry.getAllInstances();
        for (var blockEntry : state.workStates.entrySet()) {
            if (blockEntry.getValue().processingState() == 0) {
                continue;
            }
            BlockPos workBlock = blockEntry.getKey();
            net.minecraft.world.entity.LivingEntity nearest = findNearestVillager(level, state, workBlock);
            if (nearest == null) {
                continue;
            }
            for (JobPhaseModifier rule : rules) {
                rule.afterWarpRecovery(level, nearest, workBlock);
            }
        }
    }

    private static net.minecraft.world.entity.LivingEntity findNearestVillager(
            ServerLevel level,
            MCTownState state,
            BlockPos workBlock
    ) {
        net.minecraft.world.entity.LivingEntity nearest = null;
        double nearestDist = Double.MAX_VALUE;
        for (TownState.VillagerData<?> vData : state.villagers) {
            net.minecraft.world.entity.Entity entity = level.getEntity(vData.uuid);
            if (!(entity instanceof net.minecraft.world.entity.LivingEntity living)) {
                continue;
            }
            double dist = workBlock.distSqr(new BlockPos(
                    (int) vData.xPosition, (int) vData.yPosition, (int) vData.zPosition
            ));
            if (dist < nearestDist) {
                nearestDist = dist;
                nearest = living;
            }
        }
        return nearest;
    }

    private Map<ResourceLocation, Integer> snapshotContainerItems(TownFlagBlockEntity e, ServerLevel level) {
        Map<ResourceLocation, Integer> snapshot = new HashMap<>();
        ImmutableList<MCTownItem> allStacks = TownContainers.getAllStacks(e, level);
        for (MCTownItem stack : allStacks) {
            if (stack.isEmpty()) {
                continue;
            }
            ResourceLocation id = Compat.getItemId(stack.get());
            snapshot.merge(id, stack.toMCItemStack().getCount(), Integer::sum);
        }
        return snapshot;
    }

    private void sendWarpSummary(
            TownFlagBlockEntity e,
            ServerLevel level,
            long timeSinceWake,
            Map<ResourceLocation, Integer> beforeItems
    ) {
        // Only show summary for meaningful absences (at least half a MC day)
        if (timeSinceWake < 12000) {
            return;
        }

        Map<ResourceLocation, Integer> afterItems = snapshotContainerItems(e, level);

        // Compute deltas (new items produced)
        Map<ResourceLocation, Integer> deltas = new HashMap<>();
        for (Map.Entry<ResourceLocation, Integer> entry : afterItems.entrySet()) {
            int before = beforeItems.getOrDefault(entry.getKey(), 0);
            int delta = entry.getValue() - before;
            if (delta > 0) {
                deltas.put(entry.getKey(), delta);
            }
        }

        if (deltas.isEmpty()) {
            return;
        }

        long daysAway = timeSinceWake / 24000;
        String dayStr = ca.bradj.questown.town.AwayDuration.describe(timeSinceWake);

        StringBuilder items = new StringBuilder();
        int count = 0;
        for (Map.Entry<ResourceLocation, Integer> entry : deltas.entrySet()) {
            if (count > 0) {
                items.append(", ");
            }
            String itemName = entry.getKey().getPath().replace("_", " ");
            items.append(entry.getValue()).append(" ").append(itemName);
            count++;
            if (count >= 5) {
                int remaining = deltas.size() - 5;
                if (remaining > 0) {
                    items.append(", and ").append(remaining).append(" more");
                }
                break;
            }
        }

        String message = "While you were away (" + dayStr + "): " + items;
        e.messages.broadcastMessage(message);

        // Fire FirstWarp advancement if away for 1+ MC day
        if (daysAway >= 1) {
            AdvancementsInit.TUTORIAL_TRIGGER.triggerFor(
                    e.notificationRecipients(),
                    TutorialTrigger.Triggers.FirstWarp
            );
        }
    }

    /** Ticks in {@code [from, to)} that fall in the working day, {@code [0, 12000)}. */
    static long daytimeTicks(long from, long to) {
        if (to <= from) {
            return 0;
        }
        long total = 0;
        long startDay = Math.floorDiv(from, 24000L);
        long endDay = Math.floorDiv(to - 1, 24000L);
        for (long d = startDay; d <= endDay; d++) {
            long segStart = Math.max(from, d * 24000L);
            long segEnd = Math.min(to, d * 24000L + 12000L);
            if (segEnd > segStart) {
                total += segEnd - segStart;
            }
        }
        return total;
    }

    private void profileTick(long startTime) {
        if (Config.TICK_SAMPLING_RATE.get() > 0) {
            long end = System.currentTimeMillis();
            times.add((int) (end - startTime));

            if (times.size() > Config.TICK_SAMPLING_RATE.get()) {
                Questown.LOGGER.debug(
                        "[TownFlagState] Average tick length: {}",
                        times.stream().mapToInt(Integer::intValue).average()
                );
                times.clear();
            }
        }
    }

    private boolean checkForContainerChanges(
            TownFlagBlockEntity e,
            ServerLevel level,
            Iterator<ContainerTarget<MCContainer, MCTownItem>> matchIter
    ) {
        boolean containersChanged = false;

        for (int i = 0; i < Config.BASE_MAX_LOOP.get(); i++) {
            if (!matchIter.hasNext()) {
                break;
            }
            ContainerTarget<MCContainer, MCTownItem> v = matchIter.next();
            BlockPos bp = Positions.ToBlock(v.getPosition(), v.getYPosition());
            BlockEntity entity = level.getBlockEntity(bp);
            if (entity == null) {
                QT.FLAG_LOGGER.error("Entity is null at {}, but was expected to be a container", bp);
                continue;
            }
            Optional<ItemHandler> opt = Loader.handlerOf(entity);
            if (opt.isEmpty()) {
                continue;
            }
            int newValue = determineValue(opt.get());
            if (listenedBlocks.containsKey(bp)) {
                Integer oldValue = listenedBlocks.get(bp);
                if (!oldValue.equals(newValue)) {
                    e.getDebugLogger(QT.FLAG_LOGGER, DebugLogArgument.TOWN_STATE_CHANGES).log("Chest tags changed");
                    containersChanged = true;
                } else {
                    continue;
                }
            } else {
                containersChanged = true;
            }
            listenedBlocks.put(bp, newValue);
        }
        return containersChanged;
    }

    private static int determineValue(ItemHandler cap) {
        ArrayList<String> itemNames = new ArrayList<>(cap.getSlots());
        for (int i = 0; i < cap.getSlots(); i++) {
            itemNames.add(cap.getStackInSlot(i).toString());
        }
        return itemNames.hashCode();
    }

    void putStateOnTile(
            CompoundTag flagTag,
            UUID uuid,
            TownInterface.DebugLogger logger
    ) {
        if (!wake.hasWoken()) {
            // Villagers whose chunks load late aren't registered yet, so saving now would drop them.
            // TEMPORARY STOP-GAP until villager data moves into the flag; see LateVillagers.
            logger.log("[Tile] Not storing state on {} before the town wakes", uuid);
            return;
        }
        if (villagersHidden(flagTag)) {
            // Their bodies are gone, so a capture now would drop them.
            logger.log("[Tile] Not storing state on {} while its villagers are hidden", uuid);
            return;
        }
        @Nullable MCTownState state = captureState();
        if (state == null) {
            QT.FLAG_LOGGER.warn("TownState was null. Will not store.");
            return;
        }
        logger.log("[Tile] Storing state on {}: {}", uuid, state);
        CompoundTag cereal = TownStateSerializer.INSTANCE.store(state);
        flagTag.put(NBT_TOWN_STATE, cereal);
    }
}
