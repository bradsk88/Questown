package ca.bradj.questown.mobs.visitor;

import ca.bradj.questown.InventoryFullStrategy;
import ca.bradj.questown.QT;
import ca.bradj.questown.Questown;
import ca.bradj.questown.commands.DebugLogArgument;
import ca.bradj.questown.core.Config;
import ca.bradj.questown.core.UtilClean;
import ca.bradj.questown.core.VillagerUUID;
import ca.bradj.questown.core.advancements.VisitorTrigger;
import ca.bradj.questown.core.init.AdvancementsInit;
import ca.bradj.questown.core.init.EntitiesInit;
import ca.bradj.questown.gui.VillagerStats;
import ca.bradj.questown.gui.VillagerStatsMenu;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.jobs.*;
import ca.bradj.questown.jobs.declarative.nomc.WorkSeekerJob;
import ca.bradj.questown.jobs.DiningStages;
import ca.bradj.questown.jobs.declarative.DowntimeWork;
import ca.bradj.questown.jobs.gatherer.GathererUnmappedNoToolWorkQtrDay;
import ca.bradj.questown.jobs.production.ProductionStatus;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mc.Util;
import ca.bradj.questown.town.PoseInPlace;
import ca.bradj.questown.town.VillagerStatsData;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import ca.bradj.questown.town.entity.TownVillagerMobs;
import ca.bradj.questown.town.interfaces.TownInterface;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCReward;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.recreation.RecreationSiteScanner;
import ca.bradj.questown.town.recreation.SeatedGaze;
import ca.bradj.roomrecipes.serialization.MCRoom;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Dynamic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.DebugPackets;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.entity.schedule.Schedule;
import net.minecraft.world.entity.schedule.ScheduleBuilder;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import ca.bradj.questown.gui.Ingredients;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import static net.minecraft.world.entity.Pose.SLEEPING;

@SuppressWarnings("NullableProblems")
public class VisitorMobEntity extends PathfinderMob implements VillagerStats {

    public static final String DEFAULT_SCHEDULE_ID = "visitor_default_schedule";
    public static final Schedule DEFAULT_SCHEDULE = new ScheduleBuilder(new Schedule())
            .changeActivityAt(10, Activity.IDLE)
            .changeActivityAt(12500, Activity.REST)
            .build();
    public static final Map<MemoryModuleType<GlobalPos>, BiPredicate<VisitorMobEntity, Holder<PoiType>>> POI_MEMORIES = ImmutableMap.of(
            MemoryModuleType.HOME, (p_35493_, p_35494_) -> p_35494_.is(PoiTypes.HOME)
    );
    private final TripVisibility tripVisibility = new TripVisibility();
    // Built in registerGoals, which runs before field initializers.
    private @Nullable LingeringDoorGoal doorGoal;
    private static final EntityDataAccessor<Boolean> visible = SynchedEntityData.defineId(
            VisitorMobEntity.class, EntityDataSerializers.BOOLEAN
    );
    private static final EntityDataAccessor<Boolean> hasBOP = SynchedEntityData.defineId(
            VisitorMobEntity.class, EntityDataSerializers.BOOLEAN
    );
    private static final EntityDataAccessor<Boolean> seated = SynchedEntityData.defineId(
            VisitorMobEntity.class, EntityDataSerializers.BOOLEAN
    );
    private static final EntityDataAccessor<String> status = SynchedEntityData.defineId(
            VisitorMobEntity.class, EntityDataSerializers.STRING
    );
    private static final EntityDataAccessor<String> jobName = SynchedEntityData.defineId(
            VisitorMobEntity.class, EntityDataSerializers.STRING
    );
    private static final EntityDataAccessor<ItemStack> heldItem = SynchedEntityData.defineId(
            VisitorMobEntity.class, EntityDataSerializers.ITEM_STACK
    );
    private static final EntityDataAccessor<ItemStack> lastHeldItem = SynchedEntityData.defineId(
            VisitorMobEntity.class, EntityDataSerializers.ITEM_STACK
    );
    /** The villager's need as a {@link TownieNeed} name, or empty. Synced for the bubble. */
    private static final EntityDataAccessor<String> need = SynchedEntityData.defineId(
            VisitorMobEntity.class, EntityDataSerializers.STRING
    );
    /** For {@link TownieNeed#UNMET_ITEM}, the missing ingredient's string form; empty otherwise. */
    private static final EntityDataAccessor<String> unmetItem = SynchedEntityData.defineId(
            VisitorMobEntity.class, EntityDataSerializers.STRING
    );

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    private static final String NBT_TOWN_X = "town_x";
    private static final String NBT_TOWN_Y = "town_y";
    private static final String NBT_TOWN_Z = "town_z";
    private static final ImmutableList<SensorType<? extends Sensor<? super Villager>>> SENSOR_TYPES = ImmutableList.of(
            SensorType.NEAREST_BED
    );
    private static final int inventoryCapacity = 6;
    private static final float slowWalkSpeed = 0.25f;
    private static final float walkSpeed = 0.3f;
    private static final float runSpeed = 0.4f;
    private final ArrayList<Integer> tickTimes = new ArrayList<>();
    private final ArrayList<Integer> targetTimes = new ArrayList<>();
    boolean sitting = true;
    TownInterface town;
    Supplier<Job<MCHeldItem, ? extends ImmutableSnapshot<MCHeldItem, ?>, ? extends IStatus<?>>> job = this::getInitialJob;
    private int ticksWithoutJobTarget;
    private final List<Consumer<ImmutableList<Ingredient>>> ingrListeners = new ArrayList<>();
    private final List<Consumer<VillagerSleptEvent>> sleepListeners = new ArrayList<>();
    private Signals.DayTime lastBedTime = new Signals.DayTime(Signals.NIGHT_START_TICK);
    private @Nullable Vec3 lastPos = null;

    public WorkToUndo getWorkToUndo() {
        return workToUndo;
    }

    private @Nullable WorkToUndo workToUndo;
    private BlockPos wanderTarget;
    /** Hurt units a lethal hit adds; each heals in DamageTicks awake, faster in bed. */
    private static final int HURT_DAMAGE_UNITS = 6;
    private boolean killedOnPurpose;
    private final List<ChangeListener> changeListeners = new ArrayList<>();
    private boolean initialized;
    private final Collection<Function<Void, Void>> cleanupJobListeners = new ArrayList<>();
    private int freezeTicks;
    /** Ticks in a row the job has been IDLE; 0 when a job is set. Server only, not saved. */
    private int idleTicks;
    private final NeedHold needHold = new NeedHold();

    public VisitorMobEntity(
            EntityType<? extends PathfinderMob> ownType,
            Level level,
            TownInterface town
    ) {
        super(ownType, level);
        this.setCanPickUpLoot(true);
        this.town = town;
        if (town != null) {
            initBrain();
            setArrowCount((int) (town.getVillagerHandle()
                                     .getDamageTicksLeft(uuid) / Compat.configGet(Config.DAMAGE_TICKS).get()));
        }
        this.changeListeners.add(() -> {
            Collection<Ingredient> ing = ServerJobsRegistry.getWantedResourcesProvider(getJobId())
                                                           .apply(Jobs.getHeldItems(job.get()));
            ingrListeners.forEach(l -> l.accept(ImmutableList.copyOf(ing)));
        });
    }

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    public VisitorMobEntity(
            ServerLevel level,
            TownInterface town
    ) {
        this(EntitiesInit.VISITOR.get(), level, town);
    }

    public static AttributeSupplier setAttributes() {
        return PathfinderMob
                .createMobAttributes()
                .add(Attributes.FOLLOW_RANGE, 100)
                .build();
    }

    public static ImmutableList<Pair<Integer, ? extends Behavior<? super VisitorMobEntity>>> getCorePackage(
    ) {
        return ImmutableList.of(
                Pair.of(0, new Swim(0.8F)),
                Pair.of(0, new LookAtWalkTarget()),
                Pair.of(0, new LookAtTargetSink(45, 90)),
                Pair.of(0, new WakeUp()),
                Pair.of(1, new MoveToTownTargetSink()),
                Pair.of(4, new Admire(100)),
                Pair.of(5, new CoerceWalk()),
                Pair.of(9, new ValidateBed())
        );
    }

    public static ImmutableList<Pair<Integer, ? extends Behavior<? super VisitorMobEntity>>> getRestPackage(
    ) {
        Behavior<? super VisitorMobEntity> walkTarget = new SetWalkTargetFromBlockMemory(
                MemoryModuleType.HOME, 0.5f, 1, 150, 1200
        );

        return ImmutableList.of(
                Pair.of(1, walkTarget),
                Pair.of(4, new SleepInBed()),
                Pair.of(99, new UpdateActivityFromSchedule())
        );
    }

    public static ImmutableList<Pair<Integer, ? extends Behavior<? super VisitorMobEntity>>> getIdlePackage(
            VisitorMobEntity entity
    ) {
        ImmutableList.Builder<Pair<Integer, ? extends Behavior<? super VisitorMobEntity>>> b = ImmutableList.builder();
        b.add(Pair.of(3, new LookAtWalkTarget()));
        b.add(Pair.of(99, new UpdateActivityFromSchedule()));
        return b.build();
    }

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    // TODO: Make this abstract or injectable
    @SuppressWarnings({"rawtypes", "unchecked"})
    @NotNull
    private Job<MCHeldItem, ? extends ImmutableSnapshot<MCHeldItem, ?>, ? extends IStatus<?>> getInitialJob() {
        Job j = ServerJobsRegistry.getInitialJobForVillager(uuid);
        // Technically this also gets us item updates because item changes cause status to go back to IDLE
        // But this is admittedly a bit fragile.
        this.cleanupJobListeners.add(j.addStatusListener(getNotifiedOfJobStatusChanges()));
        return j;
    }

    public BlockPos getLookTarget() {
        return job.get().getLook();
    }

    public boolean tryGiveItem(
            MCHeldItem v,
            InventoryFullStrategy inventoryFullStrategy
    ) {
        if (job.get().addToEmptySlot(v)) {
            return true;
        }
        // TODO: Remember the location of the drop and come back to pick them up
        if (inventoryFullStrategy.equals(InventoryFullStrategy.REMOVE_FROM_WORLD)) {
            return false;
        }
        ItemEntity item = new ItemEntity(getLevel(), getX(), getY(), getZ(), v.get().toMCItemStack());
        getLevel().addFreshEntity(item);
        return false;
    }

    public void addSleepListener(Consumer<VillagerSleptEvent> l) {
        this.sleepListeners.add(l);
    }

    public void clearWorkToUndo() {
        this.workToUndo = null;
    }

    /** Forgets one recorded insert, for an insert that was undone. */
    public void forgetInsertedItem(MCHeldItem item) {
        this.workToUndo = WorkToUndo.without(this.workToUndo, item);
    }

    public boolean hasBlockOfProgress() {
        Boolean hasBOP = this.entityData.get(VisitorMobEntity.hasBOP);
        return hasBOP;
    }

    @SuppressWarnings("removal")
    public @Nullable VillagerUUID getVUID() {
        return VillagerUUID.from(getUUID());
    }

    public record WorkToUndo(
            JobID jobID,
            BlockPos pos,
            ImmutableList<MCHeldItem> itemsInserted
    ) {
        public static WorkToUndo and(
                @Nullable VisitorMobEntity.WorkToUndo workToUndo,
                JobID id,
                BlockPos bp,
                MCHeldItem item
        ) {
            if (workToUndo == null) {
                return new WorkToUndo(id, bp, ImmutableList.of(item));
            }
            return new WorkToUndo(
                    id, bp,
                    ImmutableList.<MCHeldItem>builder().addAll(workToUndo.itemsInserted()).add(item).build()
            );
        }

        public static @Nullable WorkToUndo without(
                @Nullable VisitorMobEntity.WorkToUndo workToUndo,
                MCHeldItem item
        ) {
            if (workToUndo == null) {
                return null;
            }
            List<MCHeldItem> left = new ArrayList<>(workToUndo.itemsInserted());
            int last = left.lastIndexOf(item);
            if (last < 0) {
                return workToUndo;
            }
            left.remove(last);
            if (left.isEmpty()) {
                return null;
            }
            return new WorkToUndo(workToUndo.jobID(), workToUndo.pos(), ImmutableList.copyOf(left));
        }
    }

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    /**
     * @deprecated Only the town block should call this. Everyone else should change villager jobs using
     * {@link TownInterface#changeJobForVisitorFromBoard(UUID, JobID)} instead.
     */
    @SuppressWarnings("DeprecatedIsStillUsed")
    public void setJob(Job<MCHeldItem, ? extends ImmutableSnapshot<MCHeldItem, ?>, ? extends IStatus<?>> initializedJob) {
        if (!(getLevel() instanceof ServerLevel sl)) {
            QT.VILLAGER_LOGGER.error("setJob should never be called from client side");
            return;
        }

        Job<MCHeldItem, ? extends ImmutableSnapshot<MCHeldItem, ?>, ? extends IStatus<?>> curJob = job.get();
        String curJobName = "null";
        if (curJob != null) {
            curJobName = curJob.getId().toNiceString();
        }

        Job<MCHeldItem, ? extends ImmutableSnapshot<MCHeldItem, ?>, ? extends IStatus<?>> oldJob = job.get();
        job = () -> initializedJob;
        entityData.set(jobName, initializedJob.getJobName().translationKey());
        QT.VILLAGER_LOGGER.info("Job changed to {} for {} [from {}]", initializedJob.getId(), uuid, curJobName);
        idleTicks = 0;
        clearNeedWhileWorking(initializedJob.getId(), initializedJob.getStatus());
        Collection<? extends Runnable> newCleanup = oldJob.notifyListenersOfNewJob(l -> {
            Function<Void, Void> out = initializedJob.addStatusListener(l);
            return () -> out.apply(null);
        });

        this.cleanupJobListeners.forEach(v -> v.apply(null));
        this.cleanupJobListeners.clear();
        List<Function<Void, Void>> cleanupz = newCleanup.stream().map(UtilClean::voidVoid).toList();
        this.cleanupJobListeners.addAll(cleanupz);

        this.cleanupJobListeners.add(
                initializedJob.addStatusListener(getNotifiedOfJobStatusChanges())
        );
        this.cleanupJobListeners.add(initializedJob.addItemInsertionListener(
                (bp, item) -> this.workToUndo = WorkToUndo.and(this.workToUndo, initializedJob.getId(), bp, item)
        ));
        this.cleanupJobListeners.add(initializedJob.addJobCompletionListener(
                id -> this.workToUndo = null
        ));
        this.cleanupJobListeners.add(initializedJob.addJobCompletionListener(
                id -> this.town.getPossibleWork().invalidate()
        ));
        this.cleanupJobListeners.add(initializedJob.addJobCompletionListener(
                id -> {
                    Job<?, ?, ?> job = ServerJobsRegistry.getInitializedJob(sl, id, getJobJournalSnapshot(), getUUID());
                    int earned = ServerJobsRegistry.getExperienceEarned(job.getId(), job.getExperienceEarned());
                    QT.VILLAGER_LOGGER.info(
                            "[Experience] +{} from {} for {}",
                            earned, job.getId().toNiceString(), uuid
                    );
                    this.town.getVillagerHandle().addExperience(uuid, earned);
                }
        ));
    }

    private @NotNull StatusListener getNotifiedOfJobStatusChanges() {
        return new StatusListener() {
            @Override
            public Runnable jobChanged(Function<StatusListener, Runnable> listenToNewJob) {
                // Do nothing, this listener gets removed whenever a job changes
                return () -> {
                };
            }

            @Override
            public void statusChanged(IStatus<?> newStatus) {
                changeListeners.forEach(ChangeListener::Changed);
            }
        };
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(visible, true);
        this.entityData.define(hasBOP, true);
        this.entityData.define(seated, false);
        this.entityData.define(status, ProductionStatus.IDLE.name());
        this.entityData.define(jobName, "jobs.gatherer");
        this.entityData.define(heldItem, ItemStack.EMPTY);
        this.entityData.define(lastHeldItem, ItemStack.EMPTY);
        this.entityData.define(need, TownieNeed.NONE.name());
        this.entityData.define(unmetItem, "");
    }

    /** A villager stopped for lack of storage gets the bubble at once. It wins over a missing item, and clears only itself. */
    private void syncStorageNeed(IStatus<?> jobStatus) {
        boolean blocked = ca.bradj.questown.jobs.production.ProductionStatus.NO_SPACE.equals(jobStatus);
        if (blocked && getNeed() != TownieNeed.CANT_REACH) {
            setNeed(TownieNeed.NO_STORAGE);
        } else if (!blocked && getNeed() == TownieNeed.NO_STORAGE) {
            setNeed(TownieNeed.NONE);
        }
    }

    /** A missing-item or missing-room need clears the moment the villager starts working, eats or relaxes. */
    private void clearNeedWhileWorking(JobID jobId, IStatus<?> jobStatus) {
        TownieNeed n = getNeed();
        if (n != TownieNeed.UNMET_ITEM && n != TownieNeed.MISSING_ROOM) {
            return;
        }
        if (ca.bradj.questown.town.TownPossibleWork.clearsShownNeed(jobId, jobStatus, idleTicks)) {
            clearNeedNow();
        }
    }

    /** A shown need clears only once its cause has been gone a while, unless the villager is working, relaxing or eating. */
    public void setNeed(TownieNeed newNeed) {
        if (getLevel().isClientSide()) {
            return;
        }
        long tick = getLevel().getGameTime();
        if (newNeed.isNeeded()) {
            needHold.shown(tick);
        } else if (getNeed().isNeeded() && !needHold.mayClear(tick, clearsNeedAtOnce())) {
            return;
        }
        applyNeed(newNeed);
    }

    /** Clears the need without the {@link NeedHold}: the town has decided the villager no longer needs it. */
    public void clearNeedNow() {
        if (getLevel().isClientSide()) {
            return;
        }
        applyNeed(TownieNeed.NONE);
    }

    private void clearHeldNeedWhenDue() {
        if (needHold.clearDue(getLevel().getGameTime(), clearsNeedAtOnce())) {
            applyNeed(TownieNeed.NONE);
        }
    }

    private boolean clearsNeedAtOnce() {
        boolean resting = DowntimeWork.matches(getJobId()) || DiningStages.isDiner(getJobId());
        IStatus<?> s = getStatusForServer();
        // Only a storage bubble scans the chests.
        boolean storageHasRoom = getNeed() == TownieNeed.NO_STORAGE && town != null && Jobs.townHasSpace(town);
        return NeedHold.clearsAtOnce(getNeed(), resting, s != null && s.clearsNeedsAtOnce(), storageHasRoom);
    }

    private void applyNeed(TownieNeed newNeed) {
        if (newNeed.name().equals(this.entityData.get(need))) {
            return;
        }
        QT.VILLAGER_LOGGER.debug("Townie {} need is now {}", UtilClean.truncateMiddle(getUUID()), newNeed);
        this.entityData.set(need, newNeed.name());
        if (!newNeed.carriesKey()) {
            this.entityData.set(unmetItem, "");
        }
    }

    public TownieNeed getNeed() {
        return TownieNeed.fromName(this.entityData.get(need));
    }

    /** Server only: ticks in a row the job has been IDLE. */
    public int getIdleTicks() {
        return idleTicks;
    }

    /** Server only: the item behind the {@code UNMET_ITEM} need. */
    public void setUnmetItem(String itemKey) {
        if (getLevel().isClientSide()) {
            return;
        }
        this.entityData.set(unmetItem, itemKey == null ? "" : itemKey);
    }

    /** The item this villager is blocked on, or null. */
    public @Nullable Ingredient getUnmetItemIngredient() {
        if (getNeed() != TownieNeed.UNMET_ITEM) {
            return null;
        }
        String key = getUnmetItem();
        if (key.isEmpty()) {
            return null;
        }
        try {
            return Ingredients.fromString(key);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public String getUnmetItem() {
        return this.entityData.get(unmetItem);
    }

    /** The room a can't-reach need couldn't get into, or null. */
    public @Nullable ResourceLocation getUnreachableRoom() {
        if (getNeed() != TownieNeed.CANT_REACH || getUnmetItem().isEmpty()) {
            return null;
        }
        return ResourceLocation.tryParse(getUnmetItem());
    }

    public @Nullable ResourceLocation getMissingRoom() {
        if (getNeed() != TownieNeed.MISSING_ROOM || getUnmetItem().isEmpty()) {
            return null;
        }
        return ResourceLocation.tryParse(getUnmetItem());
    }


    @Override
    public boolean removeWhenFarAway(double p_21542_) {
        // See keepAlive
        return false;
    }

    @Override
    public void baseTick() {
        super.baseTick();
    }

    @Override
    public void tick() {
        super.tick();

        if (isSleeping()) {
            return; // TODO: Confirm this is ok
        }

        if (!(getLevel() instanceof ServerLevel sl)) {
            return;
        }

        if (!initialized) {
            return;
        }

        if (!town.isInitialized()) {
            return;
        }

        entityData.set(hasBOP, town.getVillagerHandle().hasBlockOfProgress(getUUID()));

        if (freezeTicks > 0) {
            freezeTicks--;
            return;
        }

        long start = System.currentTimeMillis();
        villagerTick(sl);
        long end = System.currentTimeMillis();

        spawnIdleParticlesIfNeeded(sl);

        tickTimes.add((int) (end - start));

        Integer rate = Compat.configGet(Config.TICK_SAMPLING_RATE).get();
        if (rate != 0 && tickTimes.size() > rate) {
            town.getDebugLogger(QT.VILLAGER_LOGGER, DebugLogArgument.SAMPLING).log(
                    "VME Average tick length: {}",
                    tickTimes.stream()
                             .mapToInt(Integer::intValue)
                             .average()
            );
            tickTimes.clear();
        }
    }


    private void spawnIdleParticlesIfNeeded(ServerLevel sl) {
        if (sl.getGameTime() % 40 != 0) {
            return;
        }
        IStatus<?> s = getStatusForServer();
        if (s == null) {
            return;
        }
        if (!s.name().equals("NO_SUPPLIES")) {
            return;
        }
        addParticlesAroundSelf(sl, ParticleTypes.ANGRY_VILLAGER);
    }

    protected void addParticlesAroundSelf(ServerLevel sl, ParticleOptions p_35288_) {
        double d0 = this.random.nextGaussian() * 0.02D;
        double d1 = this.random.nextGaussian() * 0.02D;
        double d2 = this.random.nextGaussian() * 0.02D;
        sl.sendParticles(p_35288_, this.getRandomX(1.0D), this.getRandomY() + 1.0D, this.getRandomZ(1.0D), 2, 0, d0, d1, d2);
    }

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    private void villagerTick(ServerLevel sl) {
        detectNearbyDistractions(sl);
        town.getVillagerHandle().getLookTarget(getVUID()).ifPresentOrElse(
                lookControl::setLookAt,
                () -> lookWithoutTarget(sl)
        );

        boolean starving = town.getVillagerHandle().isStarving(getVUID());
        setPose(starving ? Pose.CROUCHING : Pose.STANDING);
        if (entityData.get(visible) && starving && Compat.getRandomInt(sl, 10) == 0) {
            addParticlesAroundSelf(sl, ParticleTypes.EFFECT);
        }

        if (ticksWithoutJobTarget > Compat.configGet(Config.MAX_TICKS_WITHOUT_SUPPLIES).get()) {
            JobID seeker = WorkSeekerJob.getIDForRoot(job.get().getId());
            town.getVillagerHandle().changeJobForVillager(getVUID(), seeker, false);
        }

        if (isInWall()) {
            Vec3 nudged = position().add(-1.0 + (random.nextDouble() * 2.0), 0, -1.0 + (random.nextDouble() * 2.0));
            town.getDebugLogger(QT.VILLAGER_LOGGER, DebugLogArgument.VILLAGER_NAVIGATION).log(
                    "Villager is stuck in wall. Nudging to {}", nudged
            );
            moveTo(nudged);
        }

        Job<?, ?, ? extends IStatus<?>> j = job.get();

        if (j.getStatus() == null || j.getStatus().isUnset()) {
            @Nullable String s = getStatusForClient();
            j.initializeStatusFromEntityData(s);
        }
        j.tick(town, this, getDirection());
        if (getLevel().isClientSide()) {
            return;
        }

        applyPoseAndSeat(j.getId());

        if (seat == null) {
            trySetWalkTargetFromJob(j);
        }

        if (town == null) {
            QT.VILLAGER_LOGGER.error("Visitor mob's parent could not be determined. Removing");
            remove(RemovalReason.DISCARDED);
            return;
        } else {
            town.getVillagerHandle().validateEntity(this);
        }

        if (doorGoal != null) {
            doorGoal.tickLingeringDoor();
        }
        boolean vis = tripVisibility.next(this.entityData.get(visible), !j.shouldDisappear(town, position()));
        if (!vis) {
            if (job.get().getId().rootId().equals("gatherer")) {
                AdvancementsInit.VISITOR_TRIGGER.triggerForNearestPlayer(
                        sl,
                        VisitorTrigger.Triggers.FirstLeaveToGather,
                        blockPosition()
                );
            }
        }
        if (vis != this.entityData.get(visible)) {
            // Sparkles where the villager leaves or comes back, rather than vanishing.
            Vec3 sparkle = TripVisibility.sparkleAt(vis, position(), j.getWorkSpotBlock());
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, sparkle.x, sparkle.y + 0.8, sparkle.z, 12, 0.4, 0.6, 0.4, 0.0);
            QT.VILLAGER_LOGGER.debug("[visibility] {} {} at status {} ({}), sparkles at {}", UtilClean.truncateMiddle(uuid),
                    vis ? "shown" : "hidden", j.getStatus(), j.getId(), sparkle);
        }
        this.entityData.set(visible, vis);
        if (j.isInitialized()) {
            entityData.set(status, j.getStatusToSyncToClient());
            syncStorageNeed(j.getStatus());
            clearHeldNeedWhenDue();
            idleTicks = ProductionStatus.IDLE.equals(j.getStatus()) ? idleTicks + 1 : 0;
            clearNeedWhileWorking(j.getId(), j.getStatus());
            entityData.set(
                    heldItem, j.getInventory()
                               .getItem(0)
            );
            if (!j.getGlobalSpecialRules().contains(SpecialRules.ONLY_RENDER_FIRST_ITEM_IN_HAND)) {
                int size = j.getInventory().getContainerSize();
                boolean holdingMultiple = false;
                for (int i = 1; i < size; i++) {
                    ItemStack item = j.getInventory().getItem(size - i);
                    if (!item.isEmpty()) {
                        entityData.set(lastHeldItem, item);
                        holdingMultiple = true;
                        break;
                    }
                }
                if (!holdingMultiple) {
                    entityData.set(lastHeldItem, ItemStack.EMPTY);
                }
            }
            entityData.set(
                    heldItem, j.getInventory()
                               .getItem(0)
            );
            if (!job.get().isInitialized()) {
                QT.VILLAGER_LOGGER.error("Wat");
            }
            trackTarget();
        }
        this.useNearbyGates();
    }

    private void setLookFromBrain() {
        brain.getMemory(MemoryModuleType.WALK_TARGET).ifPresent(
                e -> lookControl.setLookAt(e.getTarget().currentPosition())
        );
    }

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    private void lookWithoutTarget(ServerLevel sl) {
        if (seat != null) {
            gazeFromSeat(sl);
            return;
        }
        setLookFromBrain();
    }

    private void applyPoseAndSeat(JobID jobId) {
        Optional<PoseInPlace> requested =
                town.getVillagerHandle().getRequestedPose(uuid);
        requested.ifPresent(this::applyRequestedPose);
        if (seat == null) {
            return;
        }
        if (requested.map(p -> !p.seated()).orElse(true)) {
            standUpFromSeat();
            return;
        }
        // A seat is for downtime: a villager called to eat or work gets up.
        if (!DowntimeWork.matches(jobId)) {
            town.getVillagerHandle().clearPoseRequests(uuid);
            standUpFromSeat();
        }
    }

    private void applyRequestedPose(PoseInPlace pose) {
        if (pose.seated()) {
            sitOn(pose);
            return;
        }
        switch (pose.pose()) {
            case SLEEPING -> getInBed(pose.place());
            default -> getOutOfBed();
        }
    }

    // Where this villager sits, or null. The pose itself is reset every tick, so this is the record.
    private @Nullable PoseInPlace seat;

    private void sitOn(PoseInPlace pose) {
        brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        brain.eraseMemory(MemoryModuleType.PATH);
        boolean sittingDown = seat == null;
        seat = pose;
        this.entityData.set(seated, true);
        this.setPos(pose.place().getX() + 0.5D, pose.feetY(), pose.place().getZ() + 0.5D);
        this.setYRot(pose.yRot());
        this.setYBodyRot(pose.yRot());
        if (sittingDown) {
            // After this the head is free to gaze (gazeFromSeat).
            this.setYHeadRot(pose.yRot());
        }
        this.setDeltaMovement(Vec3.ZERO);
        this.noPhysics = true;
    }

    private void standUpFromSeat() {
        PoseInPlace was = seat;
        seat = null;
        this.noPhysics = false;
        this.entityData.set(seated, false);
        BlockPos spot = standingSpot(was);
        this.setPos(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D);
    }

    /** Where a villager gets up to: where it sat down from, if there's still room there. */
    private BlockPos standingSpot(PoseInPlace seat) {
        return RecreationSiteScanner.isStandable(getLevel(), seat.exit())
                ? seat.exit()
                : standingSpotBeside(seat.place(), Direction.fromYRot(seat.yRot()));
    }

    /** The floor in front of the seat, else any side with room to stand, else on top of the seat. */
    private BlockPos standingSpotBeside(BlockPos seatPos, Direction front) {
        List<Direction> order = new ArrayList<>(List.of(front, front.getClockWise(), front.getCounterClockWise(), front.getOpposite()));
        for (Direction d : order) {
            BlockPos p = seatPos.relative(d);
            if (RecreationSiteScanner.isStandable(getLevel(), p)) {
                return p;
            }
        }
        return seatPos.above();
    }

    /**
     * Where this villager is saved. A seat isn't saved, so a sitter is saved
     * standing where it would get up, not inside its seat.
     */
    public Vec3 savedPosition() {
        if (seat == null) {
            return position();
        }
        BlockPos spot = standingSpot(seat);
        return new Vec3(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D);
    }

    /** Synced, so the client draws the villager seated. */
    public boolean isSeated() {
        return this.entityData.get(seated);
    }

    private long glanceUntil;
    private float glanceYaw;

    /** A seated villager watches whoever passes in front of it, else glances about. */
    private void gazeFromSeat(ServerLevel sl) {
        Vec3 eye = getEyePosition();
        List<Vec3> others = new ArrayList<>();
        sl.getEntitiesOfClass(
                LivingEntity.class,
                getBoundingBox().inflate(SeatedGaze.RADIUS),
                e -> e != this && e.isAlive() && !e.isSpectator()
                        && (e instanceof Player || e instanceof VisitorMobEntity)
        ).forEach(e -> others.add(e.getEyePosition()));
        Vec3 look = SeatedGaze.pick(eye, seat.yRot(), others)
                .orElseGet(() -> idleGlance(sl, eye));
        lookControl.setLookAt(look);
    }

    private Vec3 idleGlance(ServerLevel sl, Vec3 eye) {
        long now = Util.getTick(sl);
        if (now >= glanceUntil) {
            glanceYaw = SeatedGaze.idleGlance(Compat.getRandomInt(sl, 2 * SeatedGaze.IDLE_SPREAD + 1));
            glanceUntil = now + 60 + Compat.getRandomInt(sl, 80);
        }
        return SeatedGaze.pointAlong(eye, seat.yRot() + glanceYaw);
    }

    // Vanilla turns a still mob's body toward its head; a sitter's body keeps facing its seat.
    @Override
    protected float tickHeadTurn(float yRot, float walked) {
        if (isSeated()) {
            this.yBodyRot = this.getYRot();
            return walked;
        }
        return super.tickHeadTurn(yRot, walked);
    }

    private void trackTarget() {
        Job<MCHeldItem, ? extends ImmutableSnapshot<MCHeldItem, ?>, ? extends IStatus<?>> j = job.get();
        IStatus<?> status1 = j.getStatus();
        if (!j.isWorking()) {
            return;
        }
        if (status1 == null) {
            QT.VILLAGER_LOGGER.error("Null status");
        } else if (!status1.isCollectingSupplies()) {
            return;
        }
        BlockPos target = j.getTarget(blockPosition(), position(), town);
        if (target != null) {
            ticksWithoutJobTarget = 0;
        } else {
            ticksWithoutJobTarget++;
        }
    }

    private void trySetWalkTargetFromJob(Job<?, ?, ? extends IStatus<?>> j) {
        if (j.shouldStandStill(town, blockPosition())) {
            getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            return;
        }
        Optional<WalkTarget> curTarget = getBrain().getMemory(MemoryModuleType.WALK_TARGET);
        @Nullable BlockPos target = j.getTarget(blockPosition(), position(), town);
        if (target == null) {
            return;
        }
        Boolean isTargetDifferent = curTarget.map(t -> t.getTarget().currentBlockPosition().equals(target))
                                             .orElse(true);
        if (isTargetDifferent) {
            setWalkTarget(target);
        }
    }

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    private void detectNearbyDistractions(ServerLevel sl) {
        List<Player> ps = getLevel().getNearbyPlayers(
                TargetingConditions.forNonCombat(),
                this,
                this.getBoundingBox().inflate(16.0D, 64.0D, 16.0D)
        );
        for (Player p : ps) {
            if (isLookingAtMe(p)) {
                Long dur = Compat.configGet(Config.VILLAGER_DISTRACT_DURATION).get();
                Long cooldown = Compat.configGet(Config.VILLAGER_DISTRACT_COOLDOWN).get();
                long until = Util.getTick(sl) + dur;
                town.getVillagerHandle().setLookTarget(getVUID(), p, until, until + cooldown);
                return;
            }
        }
    }

    private boolean isLookingAtMe(Player p) {
        if (p.isCrouching()) {
            return false;
        }

        // if player is a few blocks away, don't consider them looking
        double v = p.distanceToSqr(this);
        if (v > 10) {
            return false;
        }

        Vec3 vec3 = p.getViewVector(1.0F).normalize();
        Vec3 vec31 = new Vec3(this.getX() - p.getX(), this.getEyeY() - p.getEyeY(), this.getZ() - p.getZ());
        double d0 = vec31.length();
        vec31 = vec31.normalize();
        double d1 = vec3.dot(vec31);
        return d1 > 0.95D - 0.025D / d0 && p.hasLineOfSight(this);
    }

    private void useNearbyGates() {
        if (getBrain().getMemory(MemoryModuleType.WALK_TARGET)
                      .isPresent()) {
            BlockPos on = blockPosition();
            BlockState bs = getLevel().getBlockState(on);
            if (bs.getBlock() instanceof FarmBlock) {
                on = on.above();
                bs = getLevel().getBlockState(on);
            }
            if (bs.getBlock() instanceof FenceGateBlock) {
                bs = bs.setValue(FenceGateBlock.OPEN, true);
                getLevel().setBlock(on, bs, 10);
            }
            Direction dir = getDirection();
            BlockPos front = on.relative(dir);
            BlockState fbs = getLevel().getBlockState(front);
            if (fbs.getBlock() instanceof FenceGateBlock) {
                fbs = fbs.setValue(FenceGateBlock.OPEN, true);
                getLevel().setBlock(front, fbs, 10);
            }
            front = on.relative(dir.getCounterClockWise());
            fbs = getLevel().getBlockState(front);
            if (fbs.getBlock() instanceof FenceGateBlock) {
                fbs = fbs.setValue(FenceGateBlock.OPEN, true);
                getLevel().setBlock(front, fbs, 10);
            }
            front = on.relative(dir.getClockWise());
            fbs = getLevel().getBlockState(front);
            if (fbs.getBlock() instanceof FenceGateBlock) {
                fbs = fbs.setValue(FenceGateBlock.OPEN, true);
                getLevel().setBlock(front, fbs, 10);
            }
            BlockPos behind = on.relative(getDirection().getOpposite());
            BlockState bbs = getLevel().getBlockState(behind);
            if (bbs.getBlock() instanceof FenceGateBlock) {
                bbs = bbs.setValue(FenceGateBlock.OPEN, false);
                getLevel().setBlock(behind, bbs, 10);
            }
        }
    }

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    /** Unregisters from the town on chunk unload; it registers again when it loads. */
    @Override
    public void onRemovedFromWorld() {
        super.onRemovedFromWorld();
        if (town == null || getLevel().isClientSide()) {
            return;
        }
        RemovalReason reason = getRemovalReason();
        if (reason == RemovalReason.UNLOADED_TO_CHUNK || reason == RemovalReason.UNLOADED_WITH_PLAYER) {
            town.getVillagerHandle().remove(this);
        }
    }

    @Override
    public void remove(RemovalReason p_146834_) {
        super.remove(p_146834_);
        if (p_146834_.equals(RemovalReason.KILLED)) {
            QT.VILLAGER_LOGGER.info(
                    "Townie {} died: damageSource={} directEntity={} pos=({}, {}, {})",
                    this.getVUID(),
                    getLastDamageSource(),
                    getLastDamageSource() != null ? getLastDamageSource().getDirectEntity() : null,
                    position().x,
                    position().y,
                    position().z
            );
            for (int i = 0; i < getInventory().getContainerSize(); i++) {
                getLevel().addFreshEntity(new ItemEntity(
                        getLevel(),
                        position().x,
                        position().y,
                        position().z,
                        getInventory().getItem(i)
                ));
            }
            if (town != null) {
                town.getVillagerHandle().remove(this);
            }
            if (town instanceof TownFlagBlockEntity flag) {
                flag.retireVillager(getUUID());
            }
        }
    }

    @Override
    public boolean isColliding(
            BlockPos p_20040_,
            BlockState p_20041_
    ) {
        if (getJob().shouldBeNoClip(town, blockPosition())) {
            return false;
        }
        return super.isColliding(p_20040_, p_20041_);
    }

    @Override
    public boolean canBeCollidedWith() {
        if (getJob().shouldBeNoClip(town, blockPosition())) {
            return false;
        }
        return super.canBeCollidedWith();
    }

    @Override
    public boolean canCollideWith(Entity p_20303_) {
        if (getJob().shouldBeNoClip(town, blockPosition())) {
            return false;
        }
        return super.canCollideWith(p_20303_);
    }

    @Override
    public void push(
            double p_20286_,
            double p_20287_,
            double p_20288_
    ) {
        if (getJob().shouldBeNoClip(town, blockPosition())) {
            return;
        }
        super.push(p_20286_, p_20287_, p_20288_);
    }

    private Job<MCHeldItem, ? extends ImmutableSnapshot<MCHeldItem, ?>, ? extends IStatus<?>> getJob() {
        if (getLevel().isClientSide()) {
            return ClientSideThrowingJob.INSTANCE;
        }
        return this.job.get();
    }

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    @Override
    protected void pushEntities() {
        if (getJob().shouldBeNoClip(town, blockPosition())) {
            return;
        }
        List<Entity> list = this.getLevel().getEntities(this, this.getBoundingBox(), EntitySelector.pushableBy(this));
        list = list.stream().filter(v -> !(getClass().isInstance(v) || v instanceof Player)).toList();
        // Copied from superclass
        if (!list.isEmpty()) {
            int i = this.getLevel().getGameRules().getInt(GameRules.RULE_MAX_ENTITY_CRAMMING);
            if (i > 0 && list.size() > i - 1 && this.random.nextInt(4) == 0) {
                int j = 0;

                for (Entity entity : list) {
                    if (!entity.isPassenger()) {
                        ++j;
                    }
                }

                if (j > i - 1) {
                    this.hurt(net.minecraft.world.damagesource.DamageSource.CRAMMING, 6.0F);
                }
            }

            for (Entity entity : list) {
                this.doPush(entity);
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag p_21484_) {
        super.addAdditionalSaveData(p_21484_);
        if (seat != null) {
            Vec3 at = savedPosition();
            p_21484_.put("Pos", newDoubleList(at.x, at.y, at.z));
        }
        ListTag items = new ListTag();
        // Empty slots are saved as an empty compound, keeping the slot count.
        Jobs.getItems(job.get())
            .forEach(v -> items.add(v.isEmpty() ? new CompoundTag()
                : ca.bradj.questown.mc.Compat.saveItem(getLevel(), v)));
        p_21484_.put("items", items);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag p_21450_) {
        super.readAdditionalSaveData(p_21450_);
        ListTag items = p_21450_.getList("items", Tag.TAG_COMPOUND);
        List<MCHeldItem> itemz = items
                .stream()
                .map(v -> {
                    CompoundTag tag = (CompoundTag) v;
                    // An empty compound is an empty slot.
                    ItemStack stack = tag.isEmpty()
                            ? net.minecraft.world.item.ItemStack.EMPTY
                            : ca.bradj.questown.mc.Compat.loadItem(getLevel(), tag);
                    return MCHeldItem.fromMCItemStack(stack);
                })
                .toList();
        job.get().initializeItems(itemz);
        entityData.set(status, p_21450_.getString("status"));
    }

    private void initBrain() {
        this.getBrain()
            .setMemory(MemoryModuleType.LAST_SLEPT, Optional.empty());
        this.getBrain()
            .setMemory(MemoryModuleType.LAST_WOKEN, Optional.empty());
        this.getBrain()
            .setMemory(MemoryModuleType.WALK_TARGET, Optional.empty());
        this.getBrain()
            .setMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE, Optional.empty());
        this.getBrain()
            .setMemory(MemoryModuleType.PATH, Optional.empty());
    }

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    @Override
    public ItemStack getMainHandItem() {
        return getEntityData().get(heldItem);
    }

    @Override
    public ItemStack getOffhandItem() {
        return getEntityData().get(lastHeldItem);
    }

    /** Hidden by its job, away on a trip. */
    public boolean isAwayOnTrip() {
        return !this.entityData.get(visible);
    }

    @Override
    public boolean shouldRender(
            double p_20296_,
            double p_20297_,
            double p_20298_
    ) {
        Boolean isVisible = this.entityData.get(visible);
        if (!isVisible) {
            return false;
        }
        return super.shouldRender(p_20296_, p_20297_, p_20298_);
    }

    @Override
    public boolean save(CompoundTag p_20224_) {
        if (town == null) {
            QT.VILLAGER_LOGGER.error("Town is null. This is a bug.");
            return super.save(p_20224_);
        }
        BlockPos bp = this.town.getTownFlagBasePos();
        p_20224_.putInt(NBT_TOWN_X, bp.getX());
        p_20224_.putInt(NBT_TOWN_Y, bp.getY());
        p_20224_.putInt(NBT_TOWN_Z, bp.getZ());
        return super.save(p_20224_);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(NBT_TOWN_X) && tag.contains(NBT_TOWN_Y) && tag.contains(NBT_TOWN_Z)) {
            BlockPos bp = new BlockPos(tag.getInt(NBT_TOWN_X), tag.getInt(NBT_TOWN_Y), tag.getInt(NBT_TOWN_Z));
            if (this.getLevel() instanceof ServerLevel sl) {
                BlockEntity entity = sl.getBlockEntity(bp);
                if (!(entity instanceof TownFlagBlockEntity flag)) {
                    QT.VILLAGER_LOGGER.error("Entity at {} was not a TownFlag", bp);
                    return;
                }
                this.town = flag;
                // FIXME: This can fail with "Town has not been initialized on TownVillagerHandle"
                //  This should either be retried multiple times, or this initialization
                //  should be handled by the town flag
                TownVillagerMobs.assumeStateFromTown(flag, this);
                this.initBrain();
            }
        }
    }

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    @Override
    protected PathNavigation createNavigation(Level p_21480_) {
        return new VillagerPathNavigation(this, p_21480_);
    }

    // No door malus: vanilla treats a negative malus as impassable.

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.doorGoal = new LingeringDoorGoal(this);
        this.goalSelector.addGoal(2, doorGoal);
        this.goalSelector.addGoal(2, new OpenGateGoal(this, true));
    }

    @Override
    protected Brain.Provider<?> brainProvider() {
        return Brain.provider(
                ImmutableList.of(
                        MemoryModuleType.HOME,
                        MemoryModuleType.LAST_SLEPT,
                        MemoryModuleType.LAST_WOKEN,
                        MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE,
                        MemoryModuleType.WALK_TARGET,
                        MemoryModuleType.PATH,
                        MemoryModuleType.NEAREST_BED,
                        MemoryModuleType.INTERACTION_TARGET,
                        MemoryModuleType.DISABLE_WALK_TO_ADMIRE_ITEM
                ), SENSOR_TYPES
        );
    }

    @Override
    protected Brain<?> makeBrain(Dynamic<?> p_21069_) {
        //noinspection unchecked
        Brain<VisitorMobEntity> brain = (Brain<VisitorMobEntity>) super.makeBrain(p_21069_);
        brain.setSchedule(VisitorMobEntity.DEFAULT_SCHEDULE);
        brain.addActivity(Activity.IDLE, getIdlePackage(this));
        brain.addActivity(Activity.REST, getRestPackage());
        brain.addActivity(Activity.CORE, getCorePackage());
        brain.setCoreActivities(ImmutableSet.of(Activity.CORE));
        brain.updateActivityFromSchedule(this.getLevel().getDayTime(), this.getLevel().getGameTime());
        return brain;
    }

    @Override
    public void kill() {
        // Commands and cleanup still kill; only harm sends a villager to bed.
        this.killedOnPurpose = true;
        super.kill();
    }

    @Override
    public void die(DamageSource p_21014_) {
        if (!killedOnPurpose && town != null && town.isInitialized() && getLevel() instanceof ServerLevel sl) {
            recoverFromLethalHit(sl, p_21014_);
            return;
        }
        this.releasePoi(MemoryModuleType.HOME);
        super.die(p_21014_);
    }

    /** Villagers can't die: a lethal hit sends them to their bed, hurt, and tells the players. */
    private void recoverFromLethalHit(
            ServerLevel sl,
            DamageSource source
    ) {
        Component deathMessage = getCombatTracker().getDeathMessage();
        setHealth(getMaxHealth());
        clearFire();
        setAirSupply(getMaxAirSupply());
        removeAllEffects();
        resetFallDistance();
        var villagers = town.getVillagerHandle();
        for (int i = 0; i < HURT_DAMAGE_UNITS; i++) {
            villagers.addDamage(uuid);
        }
        setArrowCount((int) (villagers.getDamageTicksLeft(uuid) / Compat.configGet(Config.DAMAGE_TICKS).get()));

        Optional<GlobalPos> bed = getBrain().getMemory(MemoryModuleType.HOME)
                                            .filter(home -> home.dimension().equals(sl.dimension()));
        if (bed.isPresent()) {
            Vec3 from = position();
            BlockPos to = bed.get().pos();
            poofHere(sl);
            getNavigation().stop();
            teleportTo(to.getX() + 0.5, to.getY() + 0.5625, to.getZ() + 0.5);
            poofHere(sl);
            QT.VILLAGER_LOGGER.info("[hurt] {} poofed from {} to its bed at {} ({})", uuid, from, to, source.getMsgId());
        } else {
            rescueToGate("hurt with no bed: " + source.getMsgId());
        }
        town.announceVillagerHurt(deathMessage);
    }

    @Override
    public void startSleeping(BlockPos p_21141_) {
        if (doorGoal != null && !getLevel().isClientSide()) {
            doorGoal.closeHeldDoor();
        }
        getInBed(p_21141_);
        this.setSleepingPos(p_21141_);
        this.brain.setMemory(MemoryModuleType.LAST_SLEPT, this.getLevel().getGameTime());
        this.brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        this.brain.eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
        this.lastBedTime = Util.getDayTime(getLevel());
    }

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    private void getInBed(BlockPos p_21141_) {
        brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        brain.eraseMemory(MemoryModuleType.PATH);
        if (this.isPassenger()) {
            this.stopRiding();
        }

        BlockState occupied = asOccupied(this.getLevel().getBlockState(p_21141_));
        if (occupied != null) {
            getLevel().setBlock(p_21141_, occupied, 3);
        }

        this.setPose(SLEEPING);
        this.setPosToBed(p_21141_);
        this.setDeltaMovement(Vec3.ZERO);
        this.hasImpulse = true;
    }

    /** The bed marked occupied, so a player can't sleep in it too; null if it isn't a bed. */
    static @Nullable BlockState asOccupied(BlockState bed) {
        if (bed.getBlock() instanceof ca.bradj.questown.blocks.HospitalBedBlock) {
            return bed.setValue(ca.bradj.questown.blocks.HospitalBedBlock.OCCUPIED, Boolean.TRUE);
        }
        if (bed.getBlock() instanceof BedBlock) {
            return bed.setValue(BedBlock.OCCUPIED, Boolean.TRUE);
        }
        return null;
    }

    private void setPosToBed(BlockPos p_21081_) {
        this.setPos(
                (double) p_21081_.getX() + 0.5D,
                (double) p_21081_.getY() + 0.6875D,
                (double) p_21081_.getZ() + 0.5D
        );
    }

    @Override
    public void stopSleeping() {
        Optional<BlockPos> sleepingPos = getOutOfBed();
        long curTime = this.getLevel().getGameTime();
        this.brain.setMemory(MemoryModuleType.LAST_WOKEN, curTime);

        sleepingPos.ifPresent(
                bed -> {
                    long nightSleepTicks = lastBedTime.ticksBeforeMidnight();
                    long ticksSlept = Util.getDayTime(getLevel()).dayTime() + nightSleepTicks;
                    sleepListeners.forEach(l -> l.accept(new VillagerSleptEvent(ticksSlept, bed)));
                }
        );

        this.setHealth(this.getMaxHealth());
    }

    private @NotNull Optional<BlockPos> getOutOfBed() {
        Optional<BlockPos> sleepingPos = this.getSleepingPos();
        sleepingPos.filter(p -> this.getLevel().hasChunkAt(p)).ifPresent(this::standUpBesideBed);
        Vec3 vec3 = this.position();
        this.setPose(Pose.STANDING);
        this.setPos(vec3.x, vec3.y, vec3.z);
        this.clearSleepingPos();
        return sleepingPos;
    }

    private void standUpBesideBed(BlockPos bedPos) {
        BlockState bs = this.getLevel().getBlockState(bedPos);
        Direction facing;
        if (bs.getBlock() instanceof ca.bradj.questown.blocks.HospitalBedBlock) {
            this.getLevel().setBlock(bedPos, bs.setValue(ca.bradj.questown.blocks.HospitalBedBlock.OCCUPIED, Boolean.FALSE), 3);
            facing = this.getDirection();
        } else if (bs.getBlock() instanceof BedBlock) {
            this.getLevel().setBlock(bedPos, bs.setValue(BedBlock.OCCUPIED, Boolean.FALSE), 3);
            facing = bs.getValue(BedBlock.FACING);
        } else {
            return;
        }
        ca.bradj.questown.town.interfaces.RoomsHolder rooms =
                town == null ? null : town.getRoomHandle();
        Vec3 standAt = BedExit.standAt(
                this.getType(), this.getLevel(), rooms, bedPos, bs, this.getYRot()
        );
        Vec3 look = Vec3.atBottomCenterOf(bedPos).subtract(standAt).normalize();
        float yRot = (float) Mth.wrapDegrees(Mth.atan2(look.z, look.x) * (double) (180F / (float) Math.PI) - 90.0D);
        this.setPos(standAt.x, standAt.y, standAt.z);
        this.setYRot(yRot);
        this.setXRot(0.0F);
    }

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    @Override
    public void aiStep() {
        this.updateSwingTime();
        super.aiStep();
    }

    @Override
    protected void customServerAiStep() {
        this.getLevel().getProfiler()
                  .push(String.format("%s_%s", Questown.MODID, "visitorBrain"));
        //noinspection unchecked
        Brain<VisitorMobEntity> brain1 = (Brain<VisitorMobEntity>) this.getBrain();
        brain1.tick((ServerLevel) this.getLevel(), this);
        this.getLevel().getProfiler()
                  .pop();
        super.customServerAiStep();

        adjustSpeed(brain1);

    }

    private void adjustSpeed(Brain<VisitorMobEntity> brain1) {
        if (!brain1.hasMemoryValue(MemoryModuleType.PATH)) {
            return;
        }
        Optional<Path> path = brain1.getMemory(MemoryModuleType.PATH);
        if (path.isEmpty()) {
            return;
        }
        Path vPath = path.get();
        int nodeCount = vPath.getNodeCount();
        if (nodeCount < 10) {
            return;
        }
        if (job.get().getGlobalSpecialRules().contains(SpecialRules.SLOW_WALK)) {
            getNavigation().setSpeedModifier(slowWalkSpeed);
            return;
        }

        if (vPath.getNextNodeIndex() > nodeCount * 0.75f) {
            getNavigation().setSpeedModifier(walkSpeed);
            return;
        }
        getNavigation().setSpeedModifier(runSpeed);
    }

    public BlockPos getWanderTarget() {
        if (town == null) {
            this.kill();
            return new BlockPos(0, 0, 0);
        }
        return this.wanderTarget;
    }

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    public void setWalkTarget(BlockPos blockPos) {
        this.wanderTarget = blockPos;
        if (blockPos == null) {
            this.getBrain()
                .eraseMemory(MemoryModuleType.WALK_TARGET);
        } else {
            this.getBrain()
                .setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(blockPos, 0.3f, 0));
        }
    }

    public BlockPos newWanderTarget() {
        if (town == null) {
            this.kill();
            return null;
        }
        long start = System.currentTimeMillis();
        BlockPos target = job.get().getTarget(blockPosition(), position(), town);
        long end = System.currentTimeMillis();

        targetTimes.add((int) (end - start));

        Integer rate = Compat.configGet(Config.TICK_SAMPLING_RATE).get();
        if (rate != 0 && targetTimes.size() > rate) {
            town.getDebugLogger(QT.PROFILE_LOGGER, DebugLogArgument.SAMPLING).log(
                    "VME Average target acquisition length: {}",
                    targetTimes.stream()
                               .mapToInt(Integer::intValue)
                               .average()
            );
            targetTimes.clear();
        }

        if (target != null) {
            this.setWalkTarget(target);
        } else {

            this.setWalkTarget(town.getRandomWanderTarget(blockPosition()));
        }
        return this.getWanderTarget();
    }

    public void releasePoi(MemoryModuleType<GlobalPos> p_35429_) {
        if (this.getLevel() instanceof ServerLevel) {
            MinecraftServer minecraftserver = ((ServerLevel) this.getLevel()).getServer();
            this.brain.getMemory(p_35429_)
                      .ifPresent((p_186306_) -> {
                          ServerLevel serverlevel = minecraftserver.getLevel(p_186306_.dimension());
                          if (serverlevel != null) {
                              PoiManager poimanager = serverlevel.getPoiManager();
                              Optional<Holder<PoiType>> optional = poimanager.getType(p_186306_.pos());
                              BiPredicate<VisitorMobEntity, Holder<PoiType>> bipredicate = POI_MEMORIES.get(p_35429_);
                              if (optional.isPresent() && bipredicate.test(this, optional.get())) {
                                  poimanager.release(p_186306_.pos());
                                  DebugPackets.sendPoiTicketCountPacket(serverlevel, p_186306_.pos());
                              }

                          }
                      });
        }
    }

    @Override
    protected void jumpFromGround() {
        BlockState onBlock = getLevel().getBlockState(blockPosition());
        if (!job.get().isJumpingAllowed(onBlock)) {
            // Jumping destroys crops. Don't do it when we don't have to
            return;
        }
        super.jumpFromGround();
    }

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    @Override
    public InteractionResult interactAt(
            Player player,
            Vec3 p_19981_,
            InteractionHand hand
    ) {
        boolean isClientSide = player.getLevel().isClientSide();
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResult.sidedSuccess(isClientSide);
        }

        if (!this.entityData.get(visible)) {
            return InteractionResult.PASS;
        }

        AdvancementsInit.VISITOR_TRIGGER.trigger(sp, VisitorTrigger.Triggers.FirstVisitor);
        Jobs.openInventoryAndStatusScreen(sp, this);

        return InteractionResult.sidedSuccess(isClientSide);
    }

    public Container getInventory() {
        return job.get().getInventory();
    }

    public @Nullable String getStatusForClient() {
        String s = entityData.get(status);
        if (s.isEmpty()) {
            return null;
        }
        return s;
    }

    public IStatus<?> getStatusForServer() {
        return job.get().getStatus();
    }

    public float getWorkProgress() {
        Job<MCHeldItem, ? extends ImmutableSnapshot<MCHeldItem, ?>, ? extends IStatus<?>> j = job.get();
        if (j instanceof ca.bradj.questown.jobs.declarative.DeclarativeJob dj && town != null) {
            return dj.getWorkProgress(town);
        }
        return -1;
    }

    /** The job's work-site progress, for the inspect command; null when there is none. */
    public @Nullable String getWorkProgressDebug() {
        Job<MCHeldItem, ? extends ImmutableSnapshot<MCHeldItem, ?>, ? extends IStatus<?>> j = job.get();
        if (j instanceof ca.bradj.questown.jobs.declarative.DeclarativeJob dj && town != null) {
            return dj.getWorkProgressDebug(town);
        }
        return null;
    }

    /** The trip this villager is on, or null. */
    public @Nullable LeaverReturn getLeaverReturn() {
        if (town == null) {
            return null;
        }
        Job<MCHeldItem, ? extends ImmutableSnapshot<MCHeldItem, ?>, ? extends IStatus<?>> j = job.get();
        if (j instanceof ca.bradj.questown.jobs.declarative.DeclarativeJob dj) {
            return dj.getLeaverReturn(town);
        }
        return null;
    }

    public void addStatusListener(StatusListener l) {
        this.cleanupJobListeners.add(
                job.get().addStatusListener(l)
        );
    }

    public ImmutableSnapshot<MCHeldItem, ?> getJobJournalSnapshot() {
        return job.get().getJournalSnapshot();
    }

    @SuppressWarnings("rawtypes")
    public void initialize(
            TownInterface town,
            UUID uuid,
            double xPos,
            double yPos,
            double zPos,
            Snapshot journal
    ) {
        this.town = town;
        //noinspection unchecked
        setJob(ServerJobsRegistry.getInitializedJob(town.getServerLevel(), journal.jobId(), journal, uuid));
        this.cleanupJobListeners.add(getJob().addStatusListener(getNotifiedOfJobStatusChanges()));
        this.setPos(xPos, yPos, zPos);
        this.setUUID(uuid);
        this.initialized = true;
    }

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    public boolean isInitialized() {
        return this.initialized;
    }

    public List<Boolean> getSlotLocks() {
        return getJob().getSlotLockStatuses();
    }

    public DataSlot getLockSlot(int i) {
        return job.get().getLockSlot(i);
    }

    public JobName getJobName() {
        return job.get().getJobName();
    }

    public Collection<? extends Quest<ResourceLocation, MCRoom>> getQuests() {
        return town.getQuestHandle().getQuestsForVillager(uuid);
    }

    public List<AbstractMap.SimpleEntry<MCQuest, MCReward>> getQuestsWithRewards() {
        return town.getQuestHandle().getQuestsWithRewardsForVillager(uuid);
    }

    public boolean canAcceptJob() {
        return GathererUnmappedNoToolWorkQtrDay.ID.rootId()
                                                  .equals(job.get().getId().rootId());
    }

    public void addChangeListener(ChangeListener cl) {
        this.changeListeners.add(cl);
    }

    @Override
    public boolean hurt(
            DamageSource p_21016_,
            float p_21017_
    ) {
        if (getJob().shouldBeNoClip(town, blockPosition())) {
            return false;
        }

        // A lit campfire would burn a villager inside it; other fire still hurts.
        if ((p_21016_ == net.minecraft.world.damagesource.DamageSource.IN_FIRE || p_21016_ == net.minecraft.world.damagesource.DamageSource.ON_FIRE) && !getLevel().isClientSide() && inOrOnLitCampfire()) {
            return false;
        }

        return super.hurt(p_21016_, p_21017_);
    }

    /** Whether the villager's feet are in or on a lit campfire. */
    private boolean inOrOnLitCampfire() {
        BlockPos feet = blockPosition();
        return CampfireBlock.isLitCampfire(getLevel().getBlockState(feet))
                || CampfireBlock.isLitCampfire(getLevel().getBlockState(feet.below()));
    }

    @Override
    protected void pickUpItem(ItemEntity p_21471_) {
        // TODO: Implement picking up work-related items
//        ItemStack itemstack = p_21471_.getItem();
//        int taken = 0;
//        for (int i = 0; i < itemstack.getCount(); i++) {
//            if (this.job.addToEmptySlot(MCHeldItem.fromTown(itemstack))) {
//                taken++;
//                continue;
//            }
//            break;
//        }
//        if (taken == 0) {
//            return;
//        }
//        if (taken < itemstack.getCount()) {
//            itemstack.shrink(taken);
//            this.spawnAtLocation(itemstack);
//            p_21471_.discard();
//        }
//        if (taken > 0) {
//            this.onItemPickup(p_21471_);
//            this.take(p_21471_, itemstack.getCount());
//            p_21471_.discard();
//        }
    }


    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.

    @Override
    public String toString() {
        return String.format("%s [%s]", super.toString(), getUUID());
    }

    public JobID getJobId() {
        return job.get().getId();
    }

    /** Whether a hungry villager may switch straight to eating. Server only. */
    public boolean canInstantlySwitchToEating() {
        return job.get().canInstantlySwitchToEating();
    }

    public BlockPos getFlagPos() {
        return town.getTownFlagBasePos();
    }

    public TownInterface getTown() {
        return town;
    }

    /** Outside the town; false while away on a trip. */
    public boolean isStrandedOutsideTown() {
        if (town == null || !entityData.get(visible)) {
            return false;
        }
        return StrandedRescue.isOutsideTown(blockPosition(), town.getTownAnchors());
    }

    /** Sends a stranded villager back to the gate, with a puff and a sound. */
    public void rescueToGate(String why) {
        if (!(getLevel() instanceof ServerLevel sl)) {
            return;
        }
        Vec3 from = position();
        Vec3 to = town.getVisitorJoinPos();
        poofHere(sl);
        getNavigation().stop();
        teleportTo(to.x + 0.5, to.y, to.z + 0.5);
        poofHere(sl);
        setNeed(TownieNeed.NONE);
        QT.VILLAGER_LOGGER.info("[rescue] {} poofed from {} to the gate at {} ({})", uuid, from, to, why);
    }

    /** Dev-only: the villager's walk target, path end and can't-reach time, for {@code _qtdev nav}. */
    public String describeNav() {
        StringBuilder b = new StringBuilder();
        b.append("pos=").append(blockPosition()).append(" status=").append(getStatusForServer());
        getBrain().getMemory(MemoryModuleType.WALK_TARGET).ifPresentOrElse(
                wt -> b.append(" walkTarget=").append(wt.getTarget().currentBlockPosition())
                       .append(" closeEnough=").append(wt.getCloseEnoughDist()),
                () -> b.append(" walkTarget=none")
        );
        Path path = getNavigation().getPath();
        if (path == null) {
            b.append(" path=none");
        } else {
            b.append(" pathTarget=").append(path.getTarget())
             .append(" pathEnd=").append(path.getEndNode() == null ? "none" : path.getEndNode().asBlockPos())
             .append(" canReach=").append(path.canReach())
             .append(" node=").append(path.getNextNodeIndex()).append('/').append(path.getNodeCount());
        }
        getBrain().getMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE)
                  .ifPresent(t -> b.append(" cantReachSince=").append(t));
        b.append(" need=").append(getNeed());
        return b.toString();
    }

    private void poofHere(ServerLevel sl) {
        sl.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.8, getZ(), 20, 0.3, 0.5, 0.3, 0.02);
        Compat.playNeutralSound(sl, blockPosition(), SoundEvents.CHORUS_FRUIT_TELEPORT);
    }

    public void freeze(int ticks) {
        this.freezeTicks = ticks;
    }

    public boolean isTickFrozen() {
        return freezeTicks > 0;
    }

    public void removeStatusListener(StatusListener inventoryAndStatusMenu) {
        job.get().removeStatusListener(inventoryAndStatusMenu);
    }

    public void addWantedIngredientsListener(Consumer<ImmutableList<Ingredient>> l) {
        this.ingrListeners.add(l);
    }

    public void removeWantedIngredientsListener(Consumer<ImmutableList<Ingredient>> l) {
        this.ingrListeners.remove(l);
    }

    public void addStatsListener(VillagerStatsMenu villagerStatsMenu) {
        if (town == null || town.getServerLevel() == null) {
            return;
        }
        town.getVillagerHandle()
            .addStatsListener(getUUID(), villagerStatsMenu);
    }


    public void removeStatsListener(Consumer<VillagerStatsData> villagerStatsMenu) {
        if (town == null || town.getServerLevel() == null) {
            return;
        }
        town.getVillagerHandle()
            .removeStatsListener(getUUID(), villagerStatsMenu);
    }

    public boolean shouldStandStill() {
        return job.get().shouldStandStill(town, blockPosition());
    }

    public boolean canStopWorkingAtAnyTime() {
        return job.get().canStopWorkingAtAnyTime();
    }

    public interface ChangeListener {
        void Changed();

    }

    // NOTE: TRY NOT TO ADD MORE FUNCTIONALITY TO THIS ENTITY
    // State management should be done via the town block. This entity should
    // only handle cosmetic stuff like position, pose, etc.
}
