package ca.bradj.questown.commands.test;
import ca.bradj.questown.loader.Loader;

import ca.bradj.questown.QT;
import ca.bradj.questown.core.init.items.ItemsInit;
import ca.bradj.questown.integration.minecraft.MCContainer;
import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.items.TownWand;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.PickableRoots;
import ca.bradj.questown.jobs.ServerJobsRegistry;
import ca.bradj.questown.jobs.leaver.ContainerTarget;
import ca.bradj.questown.mobs.visitor.TownieNeed;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity;
import ca.bradj.questown.town.SchoolRooms;
import ca.bradj.questown.town.TownContainers;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import ca.bradj.questown.town.entity.TownFlags;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.Quest;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jetbrains.annotations.Nullable;
import ca.bradj.questown.blocks.RoomBlock;
import ca.bradj.questown.town.crafting.TownCraftingRecipe;
import net.minecraft.world.item.BlockItem;

import java.util.AbstractMap;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Long-running observational scenario: the executor plays the game the way a
 * player would. It builds 8 simple rectangular buildings (single door, none
 * registered), plants the flag via the real item-use path, places a campfire,
 * sleeps through nights the way the campfire sleep ends (sleepThroughTheNightIfDark), registers rooms via
 * the real wand click, and fulfils villager needs and quests by depositing
 * items into town containers. It stops when the roster reaches 5 villagers.
 *
 * <p>Everything is reported on the {@code [village]} log prefix so a watcher
 * can follow progress with {@code grep '\[village\]'}. On every
 * observation beat it also answers the two player questions: what do I know
 * about the village right now (KNOWN), and what is unclear or confusing
 * (UNCLEAR — anomalies a player could not explain from what they can see).
 */
public final class VillageGrowthExecutor {

    private enum Phase {
        RESET_ARENA,
        BUILD_VILLAGE,
        PLACE_FLAG,
        WAIT_FOR_FLAG,
        PLAY,
        RELOAD_UNLOAD,
        RELOAD_LOAD,
        CHECK_RESULTS,
        DONE
    }

    private static final String PFX = "[village] ";
    private static final int TARGET_VILLAGERS = 5;
    private static final int OBSERVE_INTERVAL = 400;
    private static final int MAX_TICKS = 24000 * 10; // 10 in-game days of headroom
    private static final int BUILDING_SIZE = 5; // outer wall span (3x3 interior)
    /** The school building sits on the row the path runs use third. */
    private static final int SCHOOL_BUILDING_Z = 22;

    private final ServerLevel level;
    private final MinecraftServer server;
    private final ServerPlayer player;
    private final BlockPos origin;

    private Phase phase = Phase.RESET_ARENA;
    private @Nullable BlockPos flagPos;
    private @Nullable TownFlagBlockEntity flag;
    private @Nullable BlockPos campfirePos;
    private final List<BlockPos> doorOffsets = new ArrayList<>();
    private final List<BlockPos> chestOffsets = new ArrayList<>();
    private int ticks = 0;
    private int waitTicks = 0;
    private final Map<String, Integer> unmetItemAttempts = new HashMap<>();
    private final Map<UUID, String> lastStarterWork = new HashMap<>();
    private long lastObservedRoster = -1;
    private boolean passed = false;
    private int passedChecks = 0;
    private int totalChecks = 0;
    private boolean welcomeMatPlaced = false;
    private boolean jobBoardPlaced = false;
    /** village/day1: stop at the cook beat and assert the day-1 beats instead of 5 villagers. */
    private final @Nullable Day1BeatChecks day1;
    /** village/day1: symptoms the game survives (self-healed stalls, ERROR lines) still fail. */
    private final @Nullable LogTripwire tripwire;
    private final List<BlockPos> buildingCorners = new ArrayList<>();
    // Keyed by batch + room id, not room id alone: a discarded room quest can come back in a new
    // batch, and that
    // copy must be handled again.
    private final java.util.Set<String> furnishedRoomQuests = new java.util.HashSet<>();
    private int nextSpareBuilding = 2;
    private boolean firstWorkRequestPosted = false;
    private boolean reloadDone = false;
    private final List<Long> releasedChunks = new ArrayList<>();
    private int reloadWait = 0;
    private long rosterBeforeReload = 0;
    /** The villager the job-change BOP was spent on; its change is due "in the morning". */
    private @Nullable java.util.UUID bopJobChangeVillager = null;
    private boolean awaitingMissedMorning = false;
    private long awaySinceMs = 0;
    private static final long ABSENCE_WALL_MS = 6000;
    private int missedMorningWait = 0;

    public VillageGrowthExecutor(
            ServerLevel level,
            MinecraftServer server,
            ServerPlayer player,
            BlockPos origin
    ) {
        this(level, server, player, origin, false, Goal.FIVE_VILLAGERS);
    }

    /** When a (non-day1) run stops. */
    public enum Goal {
        /** village/growth: the roster reaches {@link #TARGET_VILLAGERS}. */
        FIVE_VILLAGERS,
        /**
         * paths/at_fork: a curated path's starter batch has posted - a town at the fork, held as
         * the jumping-off point for path tests.
         */
        FORK,
        /**
         * paths/outfitter: play on past the fork until every curated path batch has posted and
         * completed, with a check per batch posted and per batch completed.
         */
        PATHS_FINISHED
    }

    private final Goal goal;
    private final java.util.Set<String> pathBatchesSeen = new java.util.HashSet<>();
    private final java.util.Set<String> pathBatchesDone = new java.util.HashSet<>();
    // The tick the last path batch completed, and how many non-path quests the town had then.
    private long pathsFinishedTick = -1;
    private long questsOffPathAtFinish;
    // Two nights: the path's last reward is claimed in the morning, then the next batch is built.
    private static final int PROCEDURAL_WAIT_TICKS = 24000 * 2;

    public VillageGrowthExecutor(
            ServerLevel level,
            MinecraftServer server,
            ServerPlayer player,
            BlockPos origin,
            boolean day1,
            Goal goal
    ) {
        this.goal = goal;
        this.level = level;
        this.server = server;
        this.player = player;
        this.origin = origin;
        this.day1 = day1 ? new Day1BeatChecks(player.getUUID(), this::check, this::msg, () -> firstWorkRequestPosted) : null;
        this.tripwire = day1 ? LogTripwire.attach(level::getGameTime) : null;
    }

    /** Advance one server tick. Returns true when the scenario has finished. */
    public boolean tick() {
        try {
            switch (phase) {
                case RESET_ARENA -> resetArena();
                case BUILD_VILLAGE -> buildVillage();
                case PLACE_FLAG -> placeFlag();
                case WAIT_FOR_FLAG -> waitForFlag();
                case PLAY -> play();
                case RELOAD_UNLOAD -> reloadUnload();
                case RELOAD_LOAD -> reloadLoad();
                case CHECK_RESULTS -> checkResults();
                case DONE -> { return true; }
            }
        } catch (Exception e) {
            msg("EXCEPTION in " + phase + ": " + e);
            phase = Phase.CHECK_RESULTS;
        }
        return phase == Phase.DONE;
    }

    public boolean getPassed() { return passed; }
    public int getPassedAssertions() { return passedChecks; }
    public int getTotalAssertions() { return totalChecks; }

    // ---- phases ----

    private void resetArena() {
        // The arena must cover every building row: room detection around doors on raw terrain is
        // slow.
        int farthestRow = Arrays.stream(rowZs()).map(Math::abs).max().orElse(0);
        int halfWidth = Math.max(28, farthestRow + BUILDING_SIZE + 3);
        TestArenaPreparer.PreparerOptions opts = new TestArenaPreparer.PreparerOptions(halfWidth, true);
        TestArenaPreparer.destroyNearbyFlags(level, origin, opts, player);
        TestArenaPreparer.flatten(level, origin, opts);
        msg("Arena reset around " + origin.toShortString());
        phase = Phase.BUILD_VILLAGE;
    }

    private void buildVillage() {
        doorOffsets.clear();
        chestOffsets.clear();
        buildingCorners.clear();
        // Two rows of four simple rectangular buildings, single south door. A path run adds a
        // third row: onboarding furnishes all eight, and the path's rooms (crafting room, armory,
        // smithy) and its arrivals' beds need more; the
        // showcase batch's Grand Armory and Grand Smithy need a fourth row.
        int[] xs = {-21, -9, 3, 15};
        for (int z : rowZs()) {
            for (int x : xs) {
                buildOneBuilding(new BlockPos(origin.getX() + x, origin.getY(), origin.getZ() + z));
            }
        }
        if (goal != Goal.PATHS_FINISHED) {
            buildSchoolBuilding(xs[0]);
        }
        msg("Built " + buildingCorners.size() + " buildings (" + BUILDING_SIZE + "x" + BUILDING_SIZE + ", one door each); no doors registered");
        phase = Phase.PLACE_FLAG;
    }

    /**
     * Onboarding asks for a school ahead of its first new profession, so a
     * run without the path rows gets one more building for it.
     */
    private void buildSchoolBuilding(int x) {
        BlockPos corner = new BlockPos(
                origin.getX() + x,
                origin.getY(),
                origin.getZ() + SCHOOL_BUILDING_Z
        );
        buildOneBuilding(corner);
    }

    private int[] rowZs() {
        return goal == Goal.PATHS_FINISHED ? new int[]{-16, 10, 22, 34} : new int[]{-16, 10};
    }

    /** One rectangular building: floor, plank walls, flat roof, one oak door (south), one chest. */
    private void buildOneBuilding(BlockPos corner) {
        int s = BUILDING_SIZE - 1;
        for (int dx = 0; dx <= s; dx++) {
            for (int dz = 0; dz <= s; dz++) {
                BlockPos at = corner.offset(dx, 0, dz);
                level.setBlockAndUpdate(at.below(), Blocks.DIRT.defaultBlockState());
                boolean edge = dx == 0 || dx == s || dz == 0 || dz == s;
                if (edge) {
                    boolean door = dx == s / 2 && dz == s;
                    for (int dy = 0; dy <= 2; dy++) {
                        BlockPos wall = at.above(dy);
                        if (door && dy <= 1) {
                            level.setBlockAndUpdate(wall, Blocks.OAK_DOOR.defaultBlockState()
                                    .setValue(DoorBlock.HALF, dy == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER));
                        } else {
                            level.setBlockAndUpdate(wall, Blocks.OAK_PLANKS.defaultBlockState());
                        }
                    }
                }
                level.setBlockAndUpdate(at.above(3), Blocks.OAK_PLANKS.defaultBlockState());
            }
        }
        buildingCorners.add(corner);
        doorOffsets.add(corner.offset(s / 2, 0, s));
        BlockPos chest = corner.offset(1, 0, 1);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        chestOffsets.add(chest);
    }

    private void placeFlag() {
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemsInit.TOWN_FLAG_BLOCK.get()));
        BlockPos ground = origin.below();
        level.setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState());
        var hit = new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(ground), net.minecraft.core.Direction.UP, ground, false);
        player.gameMode.useItemOn(player, level, player.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND, hit);
        flagPos = origin;
        msg("Placed flag via player useItemOn at " + flagPos.toShortString());
        check("flag-placed", TownFlagBlockEntity.getFromPos(level, flagPos) != null);
        phase = Phase.WAIT_FOR_FLAG;
        waitTicks = 0;
    }

    private void waitForFlag() {
        flag = TownFlagBlockEntity.getFromPos(level, flagPos);
        if (flag != null) {
            msg("Flag block entity live; entering PLAY loop (target: " + TARGET_VILLAGERS + " villagers)");
            phase = Phase.PLAY;
            return;
        }
        if (++waitTicks > 200) {
            msg("FAIL flag BE never appeared");
            phase = Phase.CHECK_RESULTS;
        }
    }

    /** The main loop: observe, then take the next player action. */
    private void play() {
        ticks++;
        if (ticks % OBSERVE_INTERVAL == 0) {
            observe();
        }
        if (flag == null) {
            flag = TownFlagBlockEntity.getFromPos(level, flagPos);
            if (flag == null) {
                phase = Phase.CHECK_RESULTS;
                return;
            }
        }
        long roster = flag.getVillagerHandle().size();
        if (goal == Goal.PATHS_FINISHED && trackPathBatches() && proceduralQuestsCheckDone(roster)) {
            phase = Phase.CHECK_RESULTS;
            return;
        }
        if (goal == Goal.FORK && pathStarterPosted()) {
            msg("At the fork: a curated path's starter batch is posted (roster=" + roster + ")");
            check("path-starter-posted", true);
            phase = Phase.CHECK_RESULTS;
            return;
        }
        if (day1 != null) {
            if (day1Finished()) {
                phase = Phase.CHECK_RESULTS;
                return;
            }
        } else if (goal == Goal.FIVE_VILLAGERS && roster >= TARGET_VILLAGERS) {
            msg("Roster reached " + roster + " >= " + TARGET_VILLAGERS);
            check("reached-5-villagers", true);
            phase = Phase.CHECK_RESULTS;
            return;
        }
        sleepThroughTheNightIfDark();
        if (day1 == null && ticks >= maxTicks()) {
            msg("FAIL timed out after " + maxTicks() + " ticks at roster=" + roster);
            check(timeoutCheck(), false);
            phase = Phase.CHECK_RESULTS;
            return;
        }
        if (ticks % 200 == 0) {
            // A held, FIFO-driven run: the console drives block placement,
            // registration, item supply and the day/night cycle through the
            // console (real setblock / qt registerroom / give / time commands).
            // The executor only observes, so its own act() cannot fight the
            // console. Gated by questown.village.agentDrive.
            if (System.getProperty("questown.village.agentDrive") == null) {
                act();
            }
        }
    }

    /**
     * The player sleeps at the campfire as soon as vanilla allows it (night). The wake is the real
     * one: the clock moves to the next
     * morning exactly as vanilla's sleep end computes it, and the town gets the same
     * {@link TownFlags#onSleepFinished} morning step the {@code SleepFinishedTimeEvent} drives.
     * Only the cosmetic campfire bits (temp bed, extinguish) are skipped. Saves the ~11 000
     * idle night ticks per day.
     */
    /**
     * The driver sleeps a little after dark, like a player who reads the camp-ready toast first:
     * the toast waits for vanilla's sleep gate (~12542) and Day1BeatChecks reads it at 12742.
     * Sleeping the instant isNight() turned true raced the toast (it skips sleeping players).
     */
    private static final long SLEEP_FROM_DAY_TIME = 13000;

    private void sleepThroughTheNightIfDark() {
        if (!level.isNight() || level.getDayTime() % 24000L < SLEEP_FROM_DAY_TIME) {
            return;
        }
        long now = level.getDayTime();
        long next = now + 24000L;
        long morning = next - next % 24000L;
        level.setDayTime(morning);
        TownFlags.onSleepFinished(morning);
        msg("Slept through the night at the campfire: dayTime " + now + " -> " + morning);
    }

    /** day1: run the beat checks; finished at the cook beat or on timeout (a FAIL). */
    private boolean day1Finished() {
        day1.tick(flag, level.getDayTime());
        checkMissedMorning();
        if (shouldReloadNow()) {
            startReload();
            return false;
        }
        if (day1.cookBeatReached()) {
            check("day1-reached-cook-beat", true);
            return true;
        }
        if (ticks >= MAX_TICKS) {
            msg("FAIL day1 timed out after " + MAX_TICKS + " ticks at roster=" + flag.getVillagerHandle().size());
            check("day1-reached-cook-beat", false);
            return true;
        }
        return false;
    }

    // ---- day1: reload the town mid-run (the server-restart load order) ----

    /**
     * Once, on the day after the first villager arrived while raw food is still open: a restart
     * must not let villager 2 in past the gate.
     */
    private boolean shouldReloadNow() {
        if (reloadDone || flag.getVillagerHandle().size() != 1 || Day1BeatChecks.rawFoodComplete(flag)) {
            return false;
        }
        long timeOfDay = level.getDayTime() % 24000L;
        return timeOfDay > 2000 && timeOfDay < 6000;
    }

    /** Release every chunk keeping the flag loaded and walk the player away, as on a restart. */
    private void startReload() {
        reloadDone = true;
        rosterBeforeReload = flag.getVillagerHandle().size();
        releasedChunks.clear();
        releasedChunks.addAll(level.getForcedChunks());
        for (long packed : releasedChunks) {
            net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(packed);
            level.setChunkForced(cp.x, cp.z, false);
        }
        ca.bradj.questown.mc.Compat.setSpawnChunkRadius(server, level, 0);
        movePlayer(origin.getX() + 4000, origin.getY() + 40, origin.getZ() + 4000);
        day1.pauseArrivals();
        msg("Reload: released " + releasedChunks.size() + " forced chunks, player moved away (roster=" + rosterBeforeReload + ")");
        reloadWait = 0;
        phase = Phase.RELOAD_UNLOAD;
    }

    /**
     * NeoForge's FakePlayerNetHandler makes {@code teleportTo}'s connection teleport a no-op, so
     * the fake player never moved and its chunks stayed loaded. Move the entity directly and
     * update the chunk map's view of it.
     */
    private void movePlayer(double x, double y, double z) {
        player.moveTo(x, y, z, player.getYRot(), player.getXRot());
        level.getChunkSource().move(player);
    }

    private void reloadUnload() {
        ticks++;
        if (awaySinceMs != 0) {
            returnAfterAbsence();
            return;
        }
        if (!level.isLoaded(flagPos)) {
            msg("Reload: the flag's chunk unloaded after " + reloadWait + " ticks");
            check("reload-flag-chunk-unloaded", true);
            skipToNextNoon();
            awaySinceMs = System.currentTimeMillis();
            return;
        }
        if (++reloadWait > 3000) {
            msg("FAIL reload: the flag's chunk never unloaded");
            check("reload-flag-chunk-unloaded", false);
            phase = Phase.CHECK_RESULTS;
        }
    }

    /**
     * Stay away for real time too: the flag tells a player absence from a sleep or /time jump by
     * the wall time since its last tick (TownFlagState, 5 s), and the flag BE survives this
     * reload, so a return a few ticks later (at 200 t/s) reads as "the town was awake".
     */
    private void returnAfterAbsence() {
        if (System.currentTimeMillis() - awaySinceMs < ABSENCE_WALL_MS) {
            return;
        }
        awaySinceMs = 0;
        movePlayer(origin.getX(), origin.getY() + 1, origin.getZ());
        for (long packed : releasedChunks) {
            net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(packed);
            level.setChunkForced(cp.x, cp.z, true);
        }
        reloadWait = 0;
        phase = Phase.RELOAD_LOAD;
    }

    /**
     * The player stays away past the next dawn: the flag was not ticking, so its own morning detection never sees that dawn.
     */
    private void skipToNextNoon() {
        long now = level.getDayTime();
        long noon = (now / 24000L + 1) * 24000L + 8000L;
        level.setDayTime(noon);
        msg("Reload: away overnight, world time " + now + " -> " + noon);
    }

    private void startMissedMorningCheck() {
        if (bopJobChangeVillager == null) {
            msg("FAIL missed morning: no job-change BOP was pending when the player left");
            check("missed-morning-applies-job-change", false);
            return;
        }
        awaitingMissedMorning = true;
        missedMorningWait = 0;
    }

    /** The BOP's morning job change lands when the player returns, not on the following dawn. */
    private void checkMissedMorning() {
        if (!awaitingMissedMorning) {
            return;
        }
        String root = flag.getVillagerHandle().entities().stream()
                .filter(v -> v.getUUID().equals(bopJobChangeVillager))
                .map(v -> ((VisitorMobEntity) v).getJobId().rootId())
                .findFirst().orElse(null);
        if (root != null && !"gatherer".equals(root)) {
            awaitingMissedMorning = false;
            msg("Missed morning: the BOP villager is now " + root + " after " + missedMorningWait + " ticks");
            check("missed-morning-applies-job-change", true);
            return;
        }
        if (++missedMorningWait > 400) {
            awaitingMissedMorning = false;
            msg("FAIL missed morning: the BOP villager is still " + root + " " + missedMorningWait + " ticks after the return");
            check("missed-morning-applies-job-change", false);
        }
    }

    private void reloadLoad() {
        ticks++;
        TownFlagBlockEntity reloaded = level.isLoaded(flagPos) ? TownFlagBlockEntity.getFromPos(level, flagPos) : null;
        if (reloaded != null && reloaded.getVillagerHandle().size() >= rosterBeforeReload) {
            flag = reloaded;
            msg("Reload: flag and " + reloaded.getVillagerHandle().size() + " villager(s) back after " + reloadWait + " ticks");
            check("reload-villagers-restored", true);
            day1.resumeArrivals(reloaded.getVillagerHandle().size());
            startMissedMorningCheck();
            phase = Phase.PLAY;
            return;
        }
        if (++reloadWait > 3000) {
            msg("FAIL reload: flag/villagers not back (flag=" + (reloaded != null) + ")");
            check("reload-villagers-restored", false);
            phase = Phase.CHECK_RESULTS;
        }
    }

    private void checkResults() {
        checkTripwire();
        long roster = flag != null ? flag.getVillagerHandle().size() : 0;
        passed = day1 != null || goal != Goal.FIVE_VILLAGERS ? passedChecks == totalChecks : roster >= TARGET_VILLAGERS;
        msg("========================================");
        msg("RESULT: roster=" + roster + "/" + TARGET_VILLAGERS
                + " checks=" + passedChecks + "/" + totalChecks
                + " -> " + (passed ? "PASS" : "FAIL"));
        msg("========================================");
        phase = Phase.DONE;
    }

    /** A path run gets twice growth's budget: the path is played after the onboarding. */
    private int maxTicks() {
        return goal == Goal.PATHS_FINISHED ? MAX_TICKS * 2 : MAX_TICKS;
    }

    private String timeoutCheck() {
        return switch (goal) {
            case FIVE_VILLAGERS -> "reached-5-villagers";
            case FORK -> "path-starter-posted";
            case PATHS_FINISHED -> "paths-finished";
        };
    }

    /**
     * Checks each curated path batch as it posts and as it completes; true once every batch of
     * every loaded path has done both.
     */
    private boolean trackPathBatches() {
        java.util.Map<String, Boolean> completeByTag = new java.util.HashMap<>();
        for (AbstractMap.SimpleEntry<MCQuest, ?> e : flag.getAllQuestsWithRewards()) {
            MCQuest q = e.getKey();
            q.pathBatch().ifPresent(tag -> completeByTag.merge(tag, q.isComplete(), Boolean::logicalAnd));
        }
        boolean all = true;
        for (ca.bradj.questown.town.quests.paths.QuestPath path : ca.bradj.questown.town.quests.paths.QuestPaths.all()) {
            for (ca.bradj.questown.town.quests.paths.QuestPath.Batch b : path.batches()) {
                String tag = path.batchTag(b);
                Boolean complete = completeByTag.get(tag);
                if (complete != null && pathBatchesSeen.add(tag)) {
                    check("path-batch-posted[" + tag + "]", true);
                }
                if (Boolean.TRUE.equals(complete) && pathBatchesDone.add(tag)) {
                    check("path-batch-complete[" + tag + "]", true);
                }
                all &= Boolean.TRUE.equals(complete);
            }
        }
        return all && !completeByTag.isEmpty();
    }

    /** A finished path hands the town back to the procedural quests: true once a procedural batch posts or the wait runs out. */
    private boolean proceduralQuestsCheckDone(long roster) {
        if (pathsFinishedTick < 0) {
            pathsFinishedTick = ticks;
            questsOffPathAtFinish = questsOffPath();
            msg("Every curated path batch is posted and complete (roster=" + roster + "); waiting for a procedural batch");
        }
        if (questsOffPath() > questsOffPathAtFinish) {
            msg("A procedural quest batch posted " + (ticks - pathsFinishedTick) + " ticks after the path finished");
            check("procedural-quests-after-path", true);
            return true;
        }
        if (ticks - pathsFinishedTick > PROCEDURAL_WAIT_TICKS) {
            msg("FAIL no procedural quest batch within " + PROCEDURAL_WAIT_TICKS + " ticks of the path finishing");
            check("procedural-quests-after-path", false);
            return true;
        }
        return false;
    }

    private long questsOffPath() {
        return flag.getAllQuestsWithRewards().stream()
                   .map(AbstractMap.SimpleEntry::getKey)
                   .filter(q -> q.pathBatch().isEmpty())
                   .count();
    }

    private boolean pathStarterPosted() {
        return flag.getAllQuestsWithRewards().stream()
                   .map(AbstractMap.SimpleEntry::getKey)
                   .anyMatch(q -> q.pathBatch().isPresent());
    }

    // ---- player actions (real mechanisms only) ----

    private void act() {
        if (campfirePos == null) {
            placeCampfireAndRegister();
            return;
        }
        // The welcome mat is the day-one arrival gate (campfire first, mat right after it):
        // registerWelcomeMat
        // completes the TOWN_GATE quest, which enqueues the first villager for
        // the next morning tick and posts the basics batch (job board + store
        // room). It is also the gatherer job's base-room fixture (the
        // special_quest.town_gate room) — without it the leaver job scores 0 and
        // no food deposit can clear an UNMET_ITEM need, so the townie stays
        // stuck at roster=1. Placed via the item-use path so
        // WelcomeMatBlock.getStateForPlacement registers it with the flag.
        if (!welcomeMatPlaced) {
            placeWelcomeMat();
            return;
        }
        // The basics batch (posted by the welcome-mat reward) requires the
        // job_board quest, which needs a job board (wooden sign) in a
        // registered room. Without it the batch can't complete, so the SECOND
        // villager never spawns. Place a job board block via the player
        // item-use path so the quest completes.
        if (!jobBoardPlaced) {
            placeJobBoard();
            return;
        }
        if (registerNextDoor()) {
            return;
        }
        if (fulfilUnmetItemNeeds()) {
            return;
        }
        if (feedAStarvingTown()) {
            return;
        }
        if (clearSurplusFromFullStorage()) {
            return;
        }
        if (fulfilItemQuests()) {
            return;
        }
        if (spendBopOnOpenJobChange()) {
            return;
        }
        if (spendBopOnOpenSkillUnlock()) {
            return;
        }
        requestWorkForOpenLevelQuests();
        if (furnishNextRoomQuest()) {
            return;
        }
        if (refurnishMissing()) {
            return;
        }
        if (postFirstWorkRequest()) {
            return;
        }
        if (requestPathLoot()) {
            return;
        }
        // In a manual (FIFO-driven) run the console owns the clock; the executor
        // never advances it here. Stop before any non-manual clock logic.
        if (System.getProperty("questown.village.agentDrive") != null) {
            return;
        }
    }

    private void placeCampfireAndRegister() {
        BlockPos pos = flagPos.south().south();
        level.setBlockAndUpdate(pos.below(), Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
        campfirePos = pos;
        wandClick(pos, "campfire");
        check("campfire-placed", true);
    }

    /** Place the welcome mat block the gatherer job needs (player item-use path). */
    private void placeWelcomeMat() {
        BlockPos pos = flagPos.east();
        level.setBlockAndUpdate(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        ItemStack mat = new ItemStack(ca.bradj.questown.core.init.BlocksInit.WELCOME_MAT_BLOCK.get());
        ca.bradj.questown.blocks.TownFlagBlock.StoreParentOnNBT(mat, flagPos);
        var hit = new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(pos),
                net.minecraft.core.Direction.UP,
                pos,
                false
        );
        player.setItemInHand(InteractionHand.MAIN_HAND, mat);
        player.gameMode.useItemOn(player, level,
                player.getItemInHand(InteractionHand.MAIN_HAND),
                InteractionHand.MAIN_HAND, hit);
        // Place a chest next to the welcome mat so the job's ingredient check
        // can find food. The gatherer job's base room is special_quest.town_gate
        // (the welcome mat), and the ingredient check looks for containers at
        // the job block's location.
        BlockPos chestPos = pos.east();
        level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        welcomeMatPlaced = true;
        msg("Placed welcome mat via player useItemOn at " + pos.toShortString()
                + " with adjacent chest at " + chestPos.toShortString());
        check("welcome-mat-placed", true);
    }

    /**
     * A block-as-room quest (the mineshaft): the player crafts the block in the flag's crafting tab
     * (TownCraftingRecipe, the same owner method the tab's message
     * calls) from one of its input items, then places it outdoors.
     * Placing a flag-stamped room block registers its room.
     */
    private @Nullable TownCraftingRecipe townRecipeMakingRoomBlock(
            ResourceLocation roomId
    ) {
        TownCraftingRecipe making = null;
        for (TownCraftingRecipe r : TownCraftingRecipe.all(
                level.getRecipeManager()
        )) {
            if (r.result().getItem() instanceof BlockItem bi
                    && bi.getBlock() instanceof RoomBlock rb
                    && roomId.equals(RoomBlock.getRoomId(rb))) {
                making = r;
            }
        }
        return making;
    }

    private boolean craftAndPlaceRoomBlock(ResourceLocation roomId) {
        TownCraftingRecipe recipe = townRecipeMakingRoomBlock(roomId);
        if (recipe == null) {
            msg("UNCLEAR room quest " + roomId + ": no flag crafting recipe makes that block");
            return false;
        }
        ItemStack[] inputs = recipe.ingredient().getItems();
        if (inputs.length == 0) {
            msg("UNCLEAR room quest " + roomId + ": its flag recipe has no input item");
            return false;
        }
        player.getInventory().clearContent();
        player.getInventory().add(ca.bradj.questown.mc.Compat.copyWithCount(inputs[0], 1));
        recipe.craft(player, flagPos);
        ItemStack crafted = ItemStack.EMPTY;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack held = player.getInventory().getItem(i);
            if (held.is(recipe.result().getItem())) {
                crafted = player.getInventory().getItem(i);
            }
        }
        if (crafted.isEmpty()) {
            msg("FAIL crafting " + recipe.result().getItem()
                    + " at the flag gave the player nothing");
            check("room-block-crafted[" + roomId + "]", false);
            return false;
        }
        BlockPos pedestal = flagPos.west(3);
        level.setBlockAndUpdate(pedestal.below(), Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(pedestal, Blocks.GRASS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(pedestal.above(), Blocks.AIR.defaultBlockState());
        var hit = new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(pedestal),
                net.minecraft.core.Direction.UP,
                pedestal,
                false
        );
        player.setItemInHand(InteractionHand.MAIN_HAND, crafted.copy());
        player.gameMode.useItemOn(player, level,
                player.getItemInHand(InteractionHand.MAIN_HAND),
                InteractionHand.MAIN_HAND, hit);
        msg("Crafted " + recipe.result().getItem()
                + " at the flag from " + inputs[0].getItem()
                + " and placed it at " + pedestal.above().toShortString());
        check("room-block-crafted[" + roomId + "]", true);
        return true;
    }

    /** Place a job board block in a registered room (player item-use path). */
    private void placeJobBoard() {
        // Place the job board inside the first registered room (the chest room).
        // The pedestal must be an INTERIOR cell: recipe matching only sees blocks
        // in the room's space (wall cells are excluded — Questown calls
        // getBlocksInRoom with includeWallBlocks=false), so a board embedded in the
        // west wall (the old .west() cell) is never a contained block, the room
        // never matches the job_board recipe, and the quest stalls forever.
        // The chest sits at corner+1+1 (interior west-north corner); .east() is the
        // interior cell next to it.
        BlockPos pos = chestOffsets.get(0).east();
        level.setBlockAndUpdate(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
        ItemStack board = new ItemStack(ca.bradj.questown.core.init.BlocksInit.JOB_BOARD_BLOCK.get());
        ca.bradj.questown.blocks.TownFlagBlock.StoreParentOnNBT(board, flagPos);
        var hit = new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(pos),
                net.minecraft.core.Direction.UP,
                pos,
                false
        );
        player.setItemInHand(InteractionHand.MAIN_HAND, board);
        player.gameMode.useItemOn(player, level,
                player.getItemInHand(InteractionHand.MAIN_HAND),
                InteractionHand.MAIN_HAND, hit);
        jobBoardPlaced = true;
        msg("Placed job board via player useItemOn at " + pos.above().toShortString()
                + " (pedestal at " + pos.toShortString() + ")");
        check("job-board-placed", true);
    }

    /**
     * A townie's root starter work and which of it they have unlocked, logged when it changes:
     * what a player would read on the townie's jobs tab. Need surfacing only counts unlocked jobs.
     */
    private void logStarterWorkIfChanged(VisitorMobEntity t) {
        List<String> starter = new ArrayList<>();
        for (JobID j : ServerJobsRegistry.getDefaultWork(t.getJobId())) {
            boolean unlocked = flag.getVillagerHandle().isUnlocked(t.getUUID(), j);
            starter.add(j.jobId() + (unlocked ? "" : "(locked)"));
        }
        String line = t.getJobId().rootId() + " " + starter;
        if (line.equals(lastStarterWork.put(t.getUUID(), line))) {
            return;
        }
        msg("KNOWN townie " + shortId(t) + " starter work " + line);
    }

    /** Deposit the item each UNMET_ITEM townie is waiting on. Real player path: container deposit. */
    private boolean fulfilUnmetItemNeeds() {
        for (LivingEntity v : flag.getVillagerHandle().entities()) {
            VisitorMobEntity townie = (VisitorMobEntity) v;
            if (townie.getNeed() != TownieNeed.UNMET_ITEM) {
                continue;
            }
            String want = townie.getUnmetItem();
            Item item = resolveItem(want);
            if (item == null) {
                msg("UNCLEAR: townie " + shortId(townie) + " needs '" + want + "' but I cannot tell what item that is");
                continue;
            }
            // The need may be a tag (e.g. #questown:villager_food); the resolved
            // item is one member of it. Report the tag, not the member.
            msg("Resolving " + want + " -> " + ca.bradj.questown.mc.Compat.getItemName(item) + " (representative of the tag)");
            int attempts = unmetItemAttempts.merge(want, 1, Integer::sum);
            if (attempts > 3) {
                continue; // already supplied; waiting on the town to pick it up
            }
            if (deposit(new ItemStack(item, 4))) {
                msg("Deposited 4x " + want + " for townie " + shortId(townie) + " (attempt " + attempts + ")");
                check("need-fulfilled[" + want + "]", true);
                return true;
            }
            msg("UNCLEAR: townie needs " + want + " but the town has no container I can deposit into");
            return true;
        }
        return false;
    }

    private int lastFedTick = -FEED_INTERVAL_TICKS;
    private int timesFed;
    private static final int FEED_INTERVAL_TICKS = 2400;

    /**
     * Path runs only, past the fork: while a villager is starving and no chest holds villager
     * food, leave 8 cooked beef in a town chest (at most every {@link #FEED_INTERVAL_TICKS}), as a
     * player does when the town runs out of food. Past
     * the fork the onboarding food economy runs dry at roster 5-6. Logged as an intervention each time so the economy gap stays visible.
     */
    private boolean feedAStarvingTown() {
        if (goal != Goal.PATHS_FINISHED || ticks - lastFedTick < FEED_INTERVAL_TICKS || !pathStarterPosted()) {
            return false;
        }
        if (townHasVillagerFood()) {
            // Food in a chest means the diners can eat: feeding then only fills storage.
            return false;
        }
        long starving = flag.getVillagerHandle().entities().stream()
                .filter(v -> flag.getTownVillagerHandle().isStarving(ca.bradj.questown.core.VillagerUUID.from(v.getUUID())))
                .count();
        if (starving == 0 || !deposit(new ItemStack(net.minecraft.world.item.Items.COOKED_BEEF, 8))) {
            return false;
        }
        lastFedTick = ticks;
        timesFed++;
        msg("INTERVENTION fed the town 8 cooked beef (" + starving + " starving; feeding #" + timesFed + ")");
        return true;
    }

    private int lastClearedTick = -FEED_INTERVAL_TICKS;
    private int timesCleared;
    /** Copies of one item a clear leaves in the town's chests: crafting inputs stay on hand. */
    private static final int KEEP_PER_ITEM = 2;

    /**
     * Half the villagers say NO_STORAGE: take the surplus out of the chests, as a player emptying
     * them would. Board requests are standing orders and every deposit takes its own slot, so a
     * crafter on a skill's request fills the chests and the leavers stop. Keeps food,
     * anything with durability (leavers take their tools from these chests), and
     * {@link #KEEP_PER_ITEM} of everything else.
     */
    private boolean clearSurplusFromFullStorage() {
        if (goal != Goal.PATHS_FINISHED || ticks - lastClearedTick < FEED_INTERVAL_TICKS || !pathStarterPosted()) {
            return false;
        }
        List<LivingEntity> villagers = List.copyOf(flag.getVillagerHandle().entities());
        long noStorage = villagers.stream().filter(v -> ((VisitorMobEntity) v).getNeed() == TownieNeed.NO_STORAGE).count();
        if (villagers.isEmpty() || noStorage * 2 < villagers.size()) {
            return false;
        }
        java.util.Map<Item, Integer> seen = new java.util.HashMap<>();
        int taken = 0;
        for (ContainerTarget<MCContainer, MCTownItem> target : TownContainers.getAllContainers(flag, level)) {
            if (!(level.getBlockEntity(target.getBlockPos()) instanceof Container c)
                    || c instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity) {
                continue;
            }
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack st = c.getItem(i);
                if (st.isEmpty() || st.isDamageableItem() || st.is(ca.bradj.questown.core.init.TagsInit.Items.VILLAGER_FOOD)) {
                    continue;
                }
                if (seen.merge(st.getItem(), 1, Integer::sum) <= KEEP_PER_ITEM) {
                    continue;
                }
                c.setItem(i, ItemStack.EMPTY);
                taken++;
            }
            c.setChanged();
        }
        lastClearedTick = ticks;
        if (taken == 0) {
            return false;
        }
        timesCleared++;
        msg("INTERVENTION took " + taken + " surplus stacks out of the town's chests (" + noStorage + "/"
                + villagers.size() + " NO_STORAGE; clear #" + timesCleared + ")");
        return true;
    }

    private boolean townHasVillagerFood() {
        for (ContainerTarget<MCContainer, MCTownItem> target : TownContainers.getAllContainers(flag, level)) {
            if (level.getBlockEntity(target.getBlockPos()) instanceof Container c) {
                for (int i = 0; i < c.getContainerSize(); i++) {
                    if (c.getItem(i).is(ca.bradj.questown.core.init.TagsInit.Items.VILLAGER_FOOD)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Deposit items wanted by open quests. Real player path: leave them in a town chest. */
    private boolean fulfilItemQuests() {
        for (AbstractMap.SimpleEntry<MCQuest, ?> e : flag.getQuestHandle().getAllQuestsWithRewards()) {
            MCQuest q = e.getKey();
            if (q.isComplete()) {
                continue;
            }
            if (q.getType() == Quest.QuestType.LOOT) {
                // A LOOT quest counts the town's own production, so a
                // delivery never fills it; depositing for it every pass filled storage (108 coal
                // deposits) until no townie could work.
                continue;
            }
            ResourceLocation wanted = q.getWantedId();
            if (wanted == null || !"minecraft".equals(wanted.getNamespace())) {
                continue; // room/special quests handled elsewhere (door registration)
            }
            Item item = Loader.itemFromId(wanted);
            if (item == null || item == net.minecraft.world.item.Items.AIR) {
                // A tag quest (saplings): deposit the tag's first item.
                ItemStack[] inTag = ca.bradj.questown.gui.Ingredients.asIngredient(wanted).getItems();
                if (inTag.length == 0) {
                    continue;
                }
                item = inTag[0].getItem();
            }
            if (deposit(new ItemStack(item, q.getCountNeeded()))) {
                msg("Deposited " + q.getCountNeeded() + "x " + wanted + " toward quest " + q.toShortString());
                check("quest-supplied[" + wanted + "]", true);
                return true;
            }
            return false; // no container yet; door registration will fix that
        }
        return false;
    }

    /**
     * Spend a Block of Progress on a villager while a JOB_CHANGE quest is open - the
     * player's change-profession pick (owner path: JobRootChangeMessage). The second
     * villager waits on the raw-food quest, which only a
     * hunter completes, so the onboarding hunter job change is on the growth path.
     */
    private boolean spendBopOnOpenJobChange() {
        if (flag.getBlocksOfProgress() <= 0) {
            return false;
        }
        // Spend on a villager the change-profession tab red-dots (TownQuests.wantsJobChangeFrom:
        // still a gatherer) - what a player picks - not whoever is first, which re-roled the hunter.
        for (LivingEntity v : flag.getVillagerHandle().entities()) {
            VisitorMobEntity villager = (VisitorMobEntity) v;
            if (!flag.wantsJobChangeFrom(villager.getJobId())) {
                continue;
            }
            java.util.Optional<String> root = offeredQuestRoot(villager);
            if (root.isEmpty()) {
                logJobChangeUnpickable(villager);
                continue;
            }
            pickQuestRoot(villager, root.get());
            return true;
        }
        return false;
    }

    /**
     * The open job-change quest root that the villager's change-profession
     * tab or a school's lectern offers, as a player sees them.
     */
    private java.util.Optional<String> offeredQuestRoot(
            VisitorMobEntity villager
    ) {
        String currentRoot = villager.getJobId().rootId();
        return QuestRootPick.offered(
                openJobChangeRoots(villager),
                currentRoot,
                flag.hidesJobChangeFrom(villager.getJobId()),
                flag.discoveredAtSchool(currentRoot),
                SchoolRooms.hasSchool(flag)
        );
    }

    /**
     * The roots of the open job-change quests this villager may complete:
     * unowned ones and its own.
     */
    private List<String> openJobChangeRoots(VisitorMobEntity villager) {
        return flag.getQuestHandle().getAllQuestsWithRewards().stream()
                .map(AbstractMap.SimpleEntry::getKey)
                .filter(q -> q.getType() == Quest.QuestType.JOB_CHANGE)
                .filter(q -> !q.isComplete())
                .filter(q -> q.getOwner() == null
                        || q.getOwner().equals(villager.getVUID()))
                .map(q -> JobID.fromRL(q.getWantedId()).rootId())
                .distinct()
                .toList();
    }

    /**
     * The pick a player's click sends: the quest's root, paid from the
     * flag's pool, as JobRootChangeMessage#spendBopAndRequest does.
     */
    private void pickQuestRoot(VisitorMobEntity villager, String root) {
        java.util.Optional<PickableRoots.Pick> pick = PickableRoots.resolve(
                root, ServerJobsRegistry.getAllRootJobs()
        );
        boolean spent = pick.isPresent() && flag.takeOldestBop().isPresent();
        check("bop-spent-for-job-change", spent);
        if (!spent) {
            msg("FAIL no BOP spent on townie " + shortId(villager)
                    + " for " + root + " (registered root: "
                    + pick.isPresent() + ")");
            return;
        }
        java.util.Optional<JobID> taken = flag.requestJobRootChange(
                villager.getUUID(), false, pick.get().job()
        );
        msg("Spent a BOP on townie " + shortId(villager)
                + " for the open job-change quest, picked " + root
                + ": takes " + taken.map(JobID::toString).orElse("nothing"));
        bopJobChangeVillager = villager.getUUID();
    }

    /** Once per change in reason, so a wait for a school logs one line. */
    private void logJobChangeUnpickable(VisitorMobEntity villager) {
        String line = openJobChangeRoots(villager) + " for "
                + villager.getJobId().rootId() + ", school "
                + SchoolRooms.hasSchool(flag);
        if (line.equals(lastJobChangeUnpickable)) {
            return;
        }
        lastJobChangeUnpickable = line;
        msg("KNOWN open job-change quests, a BOP in hand, no tab offers "
                + "their root: " + line);
    }

    private String lastJobChangeUnpickable = "";

    /**
     * Spend a Block of Progress on a skill while a SKILL_UNLOCK quest is open (the cook batch's
     * cook skill) - the player's skills-tab spend (owner path: spendBopToUnlockSkill). Picks the
     * first node the skills tab offers a villager of the quest's root that it has not unlocked yet,
     * or the quest's own skill when it names one (curated paths). Runs after the job-change spend, so
     * an open job change gets the BOP first.
     */
    private boolean spendBopOnOpenSkillUnlock() {
        if (flag.getBlocksOfProgress() <= 0) {
            return false;
        }
        // Every open skill quest, not just the first: a path can have several open at once
        // (Outfitter: leather boots, wooden shovel, wooden sword), and one not yet unlockable must
        // not hide the others.
        List<ResourceLocation> wanted = flag.getQuestHandle().getAllQuestsWithRewards().stream()
                .map(AbstractMap.SimpleEntry::getKey)
                .filter(q -> q.getType() == Quest.QuestType.SKILL_UNLOCK && !q.isComplete())
                .map(Quest::getWantedId)
                .distinct()
                .toList();
        List<String> why = new ArrayList<>();
        for (ResourceLocation w : wanted) {
            if (spendBopOnSkillFor(w, why)) {
                return true;
            }
        }
        String line = why.toString();
        if (!wanted.isEmpty() && !line.equals(lastSkillUnlockBlocked)) {
            lastSkillUnlockBlocked = line;
            msg("KNOWN open skill quests, a BOP in hand, nothing unlockable: " + line);
        }
        return false;
    }

    /**
     * An open "Train a Crafter to level N" quest: keep every villager of that root busy with board
     * requests, the way a player would. Falls through: posting requests is not the step's whole turn.
     */
    private void requestWorkForOpenLevelQuests() {
        flag.getQuestHandle().getAllQuestsWithRewards().stream()
                .map(AbstractMap.SimpleEntry::getKey)
                .filter(q -> q.getType() == Quest.QuestType.VILLAGER_LEVEL && !q.isComplete())
                .map(q -> ca.bradj.questown.town.quests.VillagerLevelQuests.target(q.getWantedId()))
                .flatMap(java.util.Optional::stream)
                .forEach(t -> {
                    for (LivingEntity v : flag.getVillagerHandle().entities()) {
                        if (((VisitorMobEntity) v).getJobId().rootId().equals(t.root())) {
                            requestWorkToLevel(v.getUUID());
                        }
                    }
                });
    }

    private String lastSkillUnlockBlocked = "";
    private final java.util.Set<Item> levellingRequests = new java.util.HashSet<>();

    /**
     * A named skill is above the villager's level: ask the board for what its unlocked jobs make,
     * once each, so it works and levels the way a player keeps a crafter busy.
     */
    private void requestWorkToLevel(UUID villager) {
        java.util.Set<JobID> unlocked = flag.getVillagerHandle().getUnlockedJobs()
                .getOrDefault(ca.bradj.questown.core.VillagerUUID.from(villager), com.google.common.collect.ImmutableSet.of());
        for (JobID j : unlocked) {
            net.minecraft.world.item.crafting.Ingredient product = ServerJobsRegistry.getInitialRequest(level, j);
            if (product == null || product.isEmpty()) {
                continue;
            }
            Item item = product.getItems()[0].getItem();
            if (item == net.minecraft.world.item.Items.AIR || !levellingRequests.add(item)) {
                continue;
            }
            flag.requestWorkFromPlayer(ca.bradj.questown.jobs.requests.WorkRequest.of(item));
            msg("Posted a work request (" + Loader.itemIdOf(item) + ") to level townie " + villager.toString().substring(0, 8));
        }
    }

    private void withdrawLevellingRequests() {
        for (Item item : levellingRequests) {
            flag.getWorkHandle().removeWorkRequest(ca.bradj.questown.jobs.requests.WorkRequest.of(item));
        }
        if (!levellingRequests.isEmpty()) {
            msg("Removed " + levellingRequests.size() + " levelling work request(s)");
        }
        levellingRequests.clear();
    }

    /**
     * Spends a BOP on the first skills-tab node a villager of the quest's root can unlock and has
     * not, or on the quest's own skill when it names one. Adds why nothing was spendable to why.
     */
    private boolean spendBopOnSkillFor(ResourceLocation wanted, List<String> why) {
        String tree = ca.bradj.questown.town.quests.MCQuest.skillTreeRoot(wanted);
        java.util.Optional<JobID> named = ca.bradj.questown.town.quests.MCQuest.namedSkill(wanted);
        for (LivingEntity v : flag.getVillagerHandle().entities()) {
            if (!((VisitorMobEntity) v).getJobId().rootId().equals(tree)) {
                continue;
            }
            java.util.Set<JobID> unlockable = flag.getVillagerHandle().getUnlockableSkills(v.getUUID());
            java.util.Optional<JobID> node = unlockable.stream()
                    .filter(j -> !flag.getVillagerHandle().isUnlocked(v.getUUID(), j))
                    .filter(j -> named.map(j::equals).orElse(true))
                    .sorted(java.util.Comparator.comparing(JobID::toNiceString))
                    .findFirst();
            if (node.isEmpty()) {
                int villagerLevel = flag.getVillagerHandle().getVillagerLevel(v.getUUID());
                why.add(wanted.getPath() + ": townie " + shortId((VisitorMobEntity) v) + " level "
                        + villagerLevel + " offers "
                        + unlockable.stream().map(JobID::toNiceString).sorted().toList());
                if (named.isPresent() && ServerJobsRegistry.getAvailableAtLevel(named.get()) > villagerLevel) {
                    requestWorkToLevel(v.getUUID());
                }
                continue;
            }
            withdrawLevellingRequests();
            TownFlagBlockEntity.SkillUnlockResult r = flag.spendBopToUnlockSkill(v.getUUID(), node.get());
            msg("Spent a BOP on skill " + node.get().toNiceString() + " for townie "
                    + shortId((VisitorMobEntity) v) + " for the open skill-unlock quest: " + r);
            check("bop-spent-for-skill-unlock", r == TownFlagBlockEntity.SkillUnlockResult.UNLOCKED);
            return true;
        }
        return false;
    }

    /** Room quests the earlier steps already handle (door registration, mat, board, chests). */
    private static final java.util.Set<ResourceLocation> ROOM_QUESTS_HANDLED_ELSEWHERE = java.util.Set.of(
            ca.bradj.questown.town.special.SpecialQuests.CAMPFIRE,
            ca.bradj.questown.town.special.SpecialQuests.TOWN_GATE,
            ca.bradj.questown.town.special.SpecialQuests.EMPTY_ROOM,
            ca.bradj.questown.town.special.SpecialQuests.JOB_BOARD,
            ca.bradj.questown.town.special.SpecialQuests.STORE_ROOM_SMALL
    );

    /**
     * Furnish one open room quest (bedroom, kitchen, ...) the way a player would: in a spare
     * building (its chest removed, so the room matches the asked recipe), place each recipe
     * ingredient's block via the item-use path. Door registration already covers the room.
     */
    private boolean furnishNextRoomQuest() {
        for (AbstractMap.SimpleEntry<MCQuest, ?> e : flag.getQuestHandle().getAllQuestsWithRewards()) {
            MCQuest q = e.getKey();
            ResourceLocation id = q.getWantedId();
            if (q.isComplete() || q.getType() != Quest.QuestType.ROOM
                    || ROOM_QUESTS_HANDLED_ELSEWHERE.contains(id) || !furnishedRoomQuests.add(q.getBatchUUID() + "/" + id)) {
                continue;
            }
            if (ca.bradj.questown.blocks.RoomBlock.isBlockRoom(id)) {
                return craftAndPlaceRoomBlock(id);
            }
            ca.bradj.roomrecipes.recipes.RoomRecipe recipe = roomRecipe(id);
            if (recipe != null && placements(recipe).size() > FURNISH_SLOTS.size()) {
                return discardUnbuildable(q);
            }
            if (recipe == null || nextSpareBuilding >= buildingCorners.size()) {
                msg("UNCLEAR room quest " + id + ": no recipe or no spare building to furnish");
                return false;
            }
            BlockPos corner = buildingCorners.get(nextSpareBuilding++);
            List<ItemStack> rescued = emptyChest(corner.offset(1, 0, 1));
            level.setBlockAndUpdate(corner.offset(1, 0, 1), Blocks.AIR.defaultBlockState());
            int slot = 0;
            List<Placement> placed = new ArrayList<>();
            // A bed item places a whole bed, which is two of the recipe's bed entries.
            List<net.minecraft.world.item.crafting.Ingredient> toPlace = ca.bradj.questown.logic.BedHalves.oneEntryPerBed(
                    recipe.getIngredients(),
                    ing -> ing.getItems().length > 0
                            && ing.getItems()[0].getItem() instanceof net.minecraft.world.item.BedItem
            );
            for (net.minecraft.world.item.crafting.Ingredient ing : toPlace) {
                ItemStack[] options = ing.getItems();
                if (options.length == 0) {
                    continue;
                }
                Placement p = new Placement(corner.offset(FURNISH_SLOTS.get(slot++)), ca.bradj.questown.mc.Compat.copyWithCount(options[0], 1));
                placeViaItemUse(p.pos(), p.stack().copy());
                placed.add(p);
            }
            furnishings.put(q.getBatchUUID() + "/" + id, new Furnishing(id, placed, ticks));
            rescued.forEach(this::deposit);
            msg("Furnished room quest " + id + " in the building at " + corner.toShortString());
            check("room-quest-furnished[" + id + "]", true);
            return true;
        }
        return false;
    }

    /**
     * Take everything out of the spare building's chest before it is cleared for furnishing, the
     * way a player empties a chest before breaking it: clearing it would delete what the driver
     * deposited there.
     */
    private List<ItemStack> emptyChest(BlockPos pos) {
        List<ItemStack> out = new ArrayList<>();
        if (level.getBlockEntity(pos) instanceof Container c) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                if (!c.getItem(i).isEmpty()) {
                    out.add(c.getItem(i).copy());
                    c.setItem(i, ItemStack.EMPTY);
                }
            }
            c.setChanged();
        }
        return out;
    }

    private record Placement(BlockPos pos, ItemStack stack) {
    }

    private record Furnishing(ResourceLocation room, List<Placement> placements, int tick) {
    }

    /** Keyed like furnishedRoomQuests (batch uuid / room id): a completed quest is a new object. */
    private final java.util.Map<String, Furnishing> furnishings = new java.util.HashMap<>();
    private static final int REFURNISH_AFTER_TICKS = 600;

    /**
     * Re-place any furnishing block that did not land, for a room quest still open a while after
     * it was furnished: an item use onto a cell a villager stands in places nothing, silently.
     */
    private boolean refurnishMissing() {
        java.util.Set<String> open = flag.getQuestHandle().getAllQuestsWithRewards().stream()
                .map(AbstractMap.SimpleEntry::getKey)
                .filter(q -> !q.isComplete() && q.getType() == Quest.QuestType.ROOM)
                .map(q -> q.getBatchUUID() + "/" + q.getWantedId())
                .collect(java.util.stream.Collectors.toSet());
        furnishings.keySet().retainAll(open);
        for (java.util.Map.Entry<String, Furnishing> e : furnishings.entrySet()) {
            if (ticks - e.getValue().tick() < REFURNISH_AFTER_TICKS) {
                continue;
            }
            List<Placement> missing = e.getValue().placements().stream()
                    .filter(p -> level.getBlockState(p.pos()).isAir())
                    .toList();
            e.setValue(new Furnishing(e.getValue().room(), e.getValue().placements(), ticks));
            if (missing.isEmpty()) {
                continue;
            }
            missing.forEach(p -> placeViaItemUse(p.pos(), p.stack().copy()));
            msg("Re-placed " + missing.size() + " furnishing block(s) for open room quest " + e.getValue().room());
            return true;
        }
        return false;
    }

    /**
     * Where furnishing goes in a spare building's 3x3 interior (offsets from its corner): the back
     * row, then the sides, keeping a corridor from the door (south wall, middle) clear. Seven slots,
     * so the armory (armorer's table + 4 chests, curated Outfitter path) fits.
     */
    private static final List<BlockPos> FURNISH_SLOTS = List.of(
            new BlockPos(1, 0, 1), new BlockPos(2, 0, 1), new BlockPos(3, 0, 1),
            new BlockPos(1, 0, 2), new BlockPos(3, 0, 2),
            new BlockPos(1, 0, 3), new BlockPos(3, 0, 3)
    );

    /**
     * A room quest the 3x3 spare buildings can't hold (the inn: six beds) is discarded the way a
     * player's remove-batch button does; the town posts a replacement next morning.
     */
    private boolean discardUnbuildable(MCQuest q) {
        if (q.pathBatch().isPresent()) {
            // A player can't discard a path batch (not discardable), and the engine would post it
            // again at once: a room the driver can't build is a driver gap, so it fails loudly.
            msg("FAIL path room quest " + q.getWantedId() + " does not fit a spare building");
            check("path-room-fits[" + q.getWantedId() + "]", false);
            return false;
        }
        boolean removed = flag.getQuestHandle().removeBatch(q.getBatchUUID());
        msg("Discarded the batch of room quest " + q.getWantedId() + ": it does not fit a spare building -> " + removed);
        check("unbuildable-discarded[" + q.getWantedId() + "]", removed);
        return removed;
    }

    /** One item per placement (a bed item places both of the recipe's bed entries). */
    private static List<ItemStack> placements(ca.bradj.roomrecipes.recipes.RoomRecipe recipe) {
        List<net.minecraft.world.item.crafting.Ingredient> perBed = ca.bradj.questown.logic.BedHalves.oneEntryPerBed(
                recipe.getIngredients(),
                ing -> ing.getItems().length > 0
                        && ing.getItems()[0].getItem() instanceof net.minecraft.world.item.BedItem
        );
        List<ItemStack> out = new ArrayList<>();
        for (net.minecraft.world.item.crafting.Ingredient ing : perBed) {
            ItemStack[] options = ing.getItems();
            if (options.length > 0) {
                out.add(ca.bradj.questown.mc.Compat.copyWithCount(options[0], 1));
            }
        }
        return out;
    }

    private @Nullable ca.bradj.roomrecipes.recipes.RoomRecipe roomRecipe(ResourceLocation id) {
        ca.bradj.roomrecipes.recipes.RoomRecipe special =
                ca.bradj.questown.town.special.SpecialQuests.SPECIAL_QUESTS.get(id);
        if (special != null) {
            return special;
        }
        return ca.bradj.questown.mc.Compat.findRoomRecipe(level, id);
    }

    /** Place a block item at {@code pos} by using it on the floor below (player item-use path). */
    private void placeViaItemUse(BlockPos pos, ItemStack stack) {
        var hit = new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(pos.below()),
                net.minecraft.core.Direction.UP,
                pos.below(),
                false
        );
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, level, player.getItemInHand(InteractionHand.MAIN_HAND),
                InteractionHand.MAIN_HAND, hit);
    }

    /** Post one request while the first-work-request quest is open (the board's owner path). */
    private boolean postFirstWorkRequest() {
        if (firstWorkRequestPosted) {
            return false;
        }
        boolean open = flag.getQuestHandle().getAllQuestsWithRewards().stream()
                .map(AbstractMap.SimpleEntry::getKey)
                .anyMatch(q -> q.getType() == Quest.QuestType.FIRST_WORK_REQUEST && !q.isComplete());
        if (!open) {
            return false;
        }
        // Post only after the first job change lands (the morning after the BOP spend): the change
        // auto-posts the new job's starter request, which
        // must not complete this quest.
        boolean jobChanged = flag.getVillagerHandle().getVillagerJobs().values().stream()
                .anyMatch(j -> !"gatherer".equals(j.rootId()));
        if (!jobChanged) {
            return false;
        }
        flag.requestWorkFromPlayer(
                ca.bradj.questown.jobs.requests.WorkRequest.of(net.minecraft.world.item.Items.WHEAT_SEEDS));
        firstWorkRequestPosted = true;
        msg("Posted a work request (wheat seeds) for the first-work-request quest");
        check("first-work-request-posted", true);
        return true;
    }

    private final java.util.Map<ResourceLocation, Item> pathLootRequested = new java.util.HashMap<>();
    private final java.util.Set<ResourceLocation> pathLootWithdrawn = new java.util.HashSet<>();

    /**
     * Post a job-board request for each open curated-path LOOT item, once, the way a player asks
     * for "Make a wooden sword": a production job only runs while the board asks for its product,
     * and only a job change's starter work is requested automatically.
     */
    private boolean requestPathLoot() {
        for (AbstractMap.SimpleEntry<MCQuest, ?> e : flag.getQuestHandle().getAllQuestsWithRewards()) {
            MCQuest q = e.getKey();
            if (q.getType() != Quest.QuestType.LOOT || q.pathBatch().isEmpty()) {
                continue;
            }
            if (q.isComplete()) {
                withdrawPathLootRequest(q.getWantedId());
                continue;
            }
            Item item = Loader.itemFromId(q.getWantedId());
            if (item == null || item == net.minecraft.world.item.Items.AIR || pathLootRequested.containsKey(q.getWantedId())) {
                continue;
            }
            pathLootRequested.put(q.getWantedId(), item);
            flag.requestWorkFromPlayer(ca.bradj.questown.jobs.requests.WorkRequest.of(item));
            msg("Posted a work request (" + q.getWantedId() + ") for path quest " + q.toShortString());
            return true;
        }
        return false;
    }

    /**
     * Take a path request off the board once its quest is done, as a player would: left up, the
     * crafter keeps forging and uses the stock the next quests need.
     */
    private void withdrawPathLootRequest(ResourceLocation wanted) {
        Item item = pathLootRequested.get(wanted);
        if (item == null || !pathLootWithdrawn.add(wanted) || levellingRequests.contains(item)) {
            // A levelling request for the same item is still wanted (the board holds one request
            // per item, so removing this one would take that down too).
            return;
        }
        flag.getWorkHandle().removeWorkRequest(ca.bradj.questown.jobs.requests.WorkRequest.of(item));
        msg("Removed the work request (" + wanted + "): its path quest is complete");
    }

    private boolean registerNextDoor() {
        for (BlockPos door : doorOffsets) {
            boolean already = flag.getRoomHandle().getAllRegisteredDoors().stream()
                    .anyMatch(p -> p.x == door.getX() && p.z == door.getZ());
            if (already) {
                continue;
            }
            wandClick(door, "door");
            boolean nowRegistered = flag.getRoomHandle().getAllRegisteredDoors().stream()
                    .anyMatch(p -> p.x == door.getX() && p.z == door.getZ());
            check("door-registered[" + door.toShortString() + "]", nowRegistered);
            return true;
        }
        return false;
    }

    private void wandClick(BlockPos target, String what) {
        ItemStack wand = new ItemStack(ItemsInit.TOWN_WAND.get());
        ca.bradj.questown.blocks.TownFlagBlock.StoreParentOnNBT(wand, flagPos);
        player.setItemInHand(InteractionHand.MAIN_HAND, wand);
        ((TownWand) wand.getItem()).onRightClicked(() -> player, level, target, wand);
        msg("Wand-clicked " + what + " at " + target.toShortString());
    }

    /** Deposits into the first registered town container, as a player dropping items in a chest. */
    private boolean deposit(ItemStack stack) {
        List<ContainerTarget<MCContainer, MCTownItem>> containers = TownContainers.getAllContainers(flag, level);
        for (ContainerTarget<?, MCTownItem> target : containers) {
            // Chests only, as a player stocks a town: a furnace is a town container too, and
            // filling one leaves the cook unable to use it.
            if (level.getBlockEntity(target.getBlockPos()) instanceof Container c
                    && !(c instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity)) {
                for (int i = 0; i < c.getContainerSize() && !stack.isEmpty(); i++) {
                    if (c.getItem(i).isEmpty()) {
                        // Respect max stack size — a larger stack is clamped to 1
                        // on persistence (a sword count of 4 would land as 1).
                        int place = Math.min(stack.getCount(), stack.getMaxStackSize());
                        c.setItem(i, ca.bradj.questown.mc.Compat.copyWithCount(stack, place));
                        stack.shrink(place);
                    }
                }
                c.setChanged();
                if (stack.isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    // ---- observation: the two player questions ----

    private int rosterChangedTick;
    private int stallDumpedAtTick = -1;
    private static final int STALL_DUMP_AFTER_TICKS = 60000;

    /**
     * Once per stall (the roster unchanged for {@link #STALL_DUMP_AFTER_TICKS}), log the work
     * seeker's scores for every villager's root: the same dump as {@code _qtdev work_score}, for
     * unheld runs that have no console.
     */
    private void dumpWorkScoresIfStalled() {
        if (ticks - rosterChangedTick < STALL_DUMP_AFTER_TICKS || stallDumpedAtTick >= rosterChangedTick) {
            return;
        }
        stallDumpedAtTick = ticks;
        java.util.Set<String> roots = new java.util.TreeSet<>();
        flag.getVillagerHandle().entities().forEach(v -> roots.add(((VisitorMobEntity) v).getJobId().rootId()));
        for (String root : roots) {
            for (String line : flag.getPossibleWork().scoreDump(root).split("\n")) {
                msg("STALL work_score " + root + ": " + line);
            }
        }
    }

    private void observe() {
        long roster = flag != null ? flag.getVillagerHandle().size() : 0;
        long dayTime = level.getDayTime() % 24000L;
        msg("--- observe tick=" + ticks + " dayTime=" + dayTime + (level.isNight() ? " (night)" : " (day)") + " ---");

        // A) As a player, what do I know about the village?
        msg("KNOWN roster=" + roster + (roster != lastObservedRoster ? " (changed from " + lastObservedRoster + ")" : ""));
        if (roster != lastObservedRoster) {
            rosterChangedTick = ticks;
        }
        lastObservedRoster = roster;
        dumpWorkScoresIfStalled();
        for (LivingEntity v : flag.getVillagerHandle().entities()) {
            VisitorMobEntity t = (VisitorMobEntity) v;
            String need = t.getNeed() == TownieNeed.UNMET_ITEM
                    ? t.getNeed() + "(" + t.getUnmetItem() + ")" : t.getNeed().name();
            msg("KNOWN townie " + shortId(t) + " job=" + t.getJobId().rootId() + "/" + t.getJobId().jobId()
                    + " need=" + need + " pos=" + t.blockPosition().toShortString());
            logStarterWorkIfChanged(t);
        }
        List<String> open = new ArrayList<>();
        List<String> done = new ArrayList<>();
        for (AbstractMap.SimpleEntry<MCQuest, ?> e : flag.getQuestHandle().getAllQuestsWithRewards()) {
            (e.getKey().isComplete() ? done : open).add(e.getKey().toShortString());
        }
        // The lists come from the live quest handle, not a fresh snapshot: a
        // post/lose loop leaves lost-but-present entries and the same quest id accumulates.
        // Collapse repeats to
        // `entry xN` so the accumulation is a one-line log find, not a
        // duplicate wall to eyeball.
        msg("KNOWN quests open=" + collapse(open) + " done=" + collapse(done));
        msg("KNOWN registered-doors=" + flag.getRoomHandle().getAllRegisteredDoors().size()
                + " rooms=" + flag.getRoomHandle().getMatches(x -> true).size()
                + " containers=" + TownContainers.getAllContainers(flag, level).size()
                + " campfire=" + (campfirePos != null));

        // B) As a player, what is unclear or confusing about the current state?
        List<String> unclear = new ArrayList<>();
        if (roster == 0 && open.isEmpty()) {
            unclear.add("no villagers and no open quests: nothing tells me what to do next");
        }
        for (LivingEntity v : flag.getVillagerHandle().entities()) {
            VisitorMobEntity t = (VisitorMobEntity) v;
            if (t.getNeed() == TownieNeed.CANT_REACH) {
                unclear.add("townie " + shortId(t) + " cannot reach something, but I cannot see what or where");
            }
            if (t.getNeed() == TownieNeed.UNMET_ITEM
                    && TownContainers.getAllContainers(flag, level).isEmpty()) {
                unclear.add("townie " + shortId(t) + " needs " + t.getUnmetItem()
                        + " but the village has no chest in a room yet to leave it in");
            }
            if (t.getNeed() == TownieNeed.UNMET_ITEM
                    && unmetItemAttempts.getOrDefault(t.getUnmetItem(), 0) >= 3) {
                unclear.add("supplied " + t.getUnmetItem() + " 3x but townie " + shortId(t)
                        + " still reports the need");
            }
        }
        for (String q : open) {
            if (!q.contains("minecraft:")) {
                unclear.add("open quest '" + q + "' does not name an item I recognise; unsure what it wants");
            }
        }
        if (unclear.isEmpty()) {
            msg("UNCLEAR nothing: state matches expectations");
        } else {
            unclear.forEach(u -> msg("UNCLEAR " + u));
        }
    }

    // ---- helpers ----

    private @Nullable Item resolveItem(String key) {
        if (key == null) {
            return null;
        }
        // A need may be an item id (e.g. "minecraft:bread") or a tag
        // (e.g. "#questown:villager_food"). The need bubble shows the tag's representative item
        // (Ingredients.representativeItemStack), so deposit that concrete member of the tag.
        try {
            net.minecraft.world.item.crafting.Ingredient ing = ca.bradj.questown.gui.Ingredients.fromString(key);
            ItemStack stack = ca.bradj.questown.gui.Ingredients.representativeItemStack(ing);
            if (stack != null && !stack.isEmpty()) {
                return stack.getItem();
            }
        } catch (Exception e) {
            // Fall through to the plain item-name parse below.
        }
        // Fallback: treat key as a plain item name (single item, no tag).
        String name = key.replace("item:", "").trim();
        ResourceLocation rl = ResourceLocation.tryParse(name.contains(":") ? name : "minecraft:" + name);
        return rl == null ? null : Loader.itemFromId(rl);
    }

    private static String shortId(VisitorMobEntity v) {
        return v.getUUID().toString().substring(0, 8);
    }

    /**
     * Collapse repeated probe entries to {@code entry xN} (first-seen order
     * kept), so a quest handle that accumulated duplicates (a post/lose loop
     * leaving lost-but-present entries) reads as {@code Quest{id=...} x107},
     * not a 107-line wall. Single occurrences print unchanged.
     */
    private static List<String> collapse(List<String> entries) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String e : entries) {
            counts.merge(e, 1, Integer::sum);
        }
        List<String> out = new ArrayList<>(counts.size());
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            out.add(e.getValue() > 1 ? e.getKey() + " x" + e.getValue() : e.getKey());
        }
        return out;
    }

    private void checkTripwire() {
        if (tripwire == null) {
            return;
        }
        tripwire.detach();
        List<String> reseeds = tripwire.reseeds();
        List<String> errors = tripwire.errors();
        reseeds.stream().limit(5).forEach(r -> msg("  stuck work spot: " + r));
        errors.stream().limit(5).forEach(e -> msg("  error: " + e));
        check("no-stuck-work-spot-reseeds[" + reseeds.size() + "]", reseeds.isEmpty());
        check("no-questown-errors[" + errors.size() + "]", errors.isEmpty());
        List<String> doubles = tripwire.doubleAnnouncements();
        doubles.stream().limit(5).forEach(d -> msg("  back-to-back quest announcements: " + d));
        check("no-back-to-back-quest-announcements[" + doubles.size() + "]", doubles.isEmpty());
    }

    private void check(String label, boolean pass) {
        totalChecks++;
        if (pass) {
            passedChecks++;
        }
        msg((pass ? "PASS " : "FAIL ") + label);
    }

    private void msg(String s) {
        QT.FLAG_LOGGER.info(PFX + s);
    }
}
