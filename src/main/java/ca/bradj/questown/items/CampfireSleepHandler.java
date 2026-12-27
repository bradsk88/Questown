package ca.bradj.questown.items;

import ca.bradj.questown.mc.Util;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class CampfireSleepHandler {

    private static final Set<UUID> campfireSleepers = Collections.synchronizedSet(new HashSet<>());
    // Where each sleeper lies on the ground. No bed block is placed.
    private static final Map<UUID, BlockPos> sleepPositions = new ConcurrentHashMap<>();
    private static final Map<UUID, BlockPos> campfirePositions = new ConcurrentHashMap<>();
    // The flag each sleeper's campfire belongs to.
    private static final Map<UUID, BlockPos> sleepingFlagPositions = new ConcurrentHashMap<>();

    public static void beginCampfireSleep(
            ServerPlayer player,
            Level level,
            BlockPos campfirePos,
            TownFlagBlockEntity parent
    ) {
        // A double-click lands a second use before the sleep starts; ignore it.
        if (player.isSleeping()) {
            return;
        }
        BlockState campfireState = level.getBlockState(campfirePos);
        if (!campfireState.hasProperty(CampfireBlock.LIT) || !campfireState.getValue(CampfireBlock.LIT)) {
            Util.onScreenText(() -> player, "message.wand.campfire.not_lit");
            return;
        }

        BlockPos headPos = findSafeSleepPosition(level, campfirePos, player.position());
        if (headPos == null) {
            Util.onScreenText(() -> player, "message.wand.campfire.no_safe_position");
            return;
        }

        ca.bradj.questown.QT.JOB_LOGGER.dev(
                "[campfire-sleep] beginCampfireSleep player={} campfire={} sleepPos={} dayTime={} isDay={} isNight={}",
                player.getGameProfile().getName(), campfirePos, headPos,
                level.getDayTime() % 24000L, level.isDay(), level.dimensionType().hasFixedTime() ? "fixed" : !level.isDay()
        );
        Player.BedSleepingProblem problem = groundSleepProblem(player, headPos);
        if (problem != null) {
            ca.bradj.questown.QT.JOB_LOGGER.dev(
                    "[campfire-sleep] cannot sleep player={} problem={}",
                    player.getGameProfile().getName(), problem
            );
            if (problem.getMessage() != null) {
                player.displayClientMessage(problem.getMessage(), true);
            }
            return;
        }

        UUID uuid = player.getUUID();
        campfireSleepers.add(uuid);
        sleepPositions.put(uuid, headPos);
        campfirePositions.put(uuid, campfirePos);
        sleepingFlagPositions.put(uuid, parent.getBlockPos());

        // ServerPlayer.startSleepInBed reads the bed block's facing, so it can't be used on the
        // ground. Its checks are in groundSleepProblem; isSleepingAt keeps the sleep valid.
        player.startSleeping(headPos);
        player.serverLevel().updateSleepingPlayerList();
        ca.bradj.questown.QT.JOB_LOGGER.dev(
                "[campfire-sleep] sleeping started player={} isSleeping={}",
                player.getGameProfile().getName(), player.isSleeping()
        );
    }

    /** The checks {@code ServerPlayer.startSleepInBed} makes that don't need a bed, or null if the player can sleep. */
    private static @Nullable Player.BedSleepingProblem groundSleepProblem(ServerPlayer player, BlockPos pos) {
        if (player.isSleeping() || !player.isAlive()) {
            return Player.BedSleepingProblem.OTHER_PROBLEM;
        }
        if (!player.level().dimensionType().natural()) {
            return Player.BedSleepingProblem.NOT_POSSIBLE_HERE;
        }
        if (!ForgeEventFactory.fireSleepingTimeCheck(player, Optional.of(pos))) {
            return Player.BedSleepingProblem.NOT_POSSIBLE_NOW;
        }
        if (!player.isCreative()) {
            Vec3 c = Vec3.atBottomCenterOf(pos);
            AABB near = new AABB(c.x - 8.0, c.y - 5.0, c.z - 8.0, c.x + 8.0, c.y + 5.0, c.z + 8.0);
            boolean monsters = !player.level().getEntitiesOfClass(
                    Monster.class, near, m -> m.isPreventingPlayerRest(player)
            ).isEmpty();
            if (monsters) {
                return Player.BedSleepingProblem.NOT_SAFE;
            }
        }
        return null;
    }

    /** True while {@code uuid} is campfire-sleeping at {@code pos}, where there is no bed. */
    public static boolean isSleepingAt(UUID uuid, BlockPos pos) {
        return pos.equals(sleepPositions.get(uuid));
    }

    static @Nullable BlockPos findSafeSleepPosition(Level level, BlockPos campfirePos) {
        return findSafeSleepPosition(level, campfirePos, Vec3.atCenterOf(campfirePos));
    }

    /** The safe sleeping spot closest to the player. */
    static @Nullable BlockPos findSafeSleepPosition(Level level, BlockPos campfirePos, Vec3 playerPos) {
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos footCandidate = campfirePos.relative(dir);
            BlockPos headCandidate = footCandidate.relative(dir);
            if (!isSafeToLieOn(level, footCandidate) || !isSafeToLieOn(level, headCandidate)) {
                continue;
            }
            double distSq = playerPos.distanceToSqr(Vec3.atCenterOf(headCandidate));
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                best = headCandidate;
            }
        }
        return best;
    }

    private static boolean isSafeToLieOn(Level level, BlockPos pos) {
        BlockPos below = pos.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
            return false;
        }
        return isClearForSleep(level, pos) && isClearForSleep(level, pos.above());
    }

    private static boolean isClearForSleep(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        // A solid block (the flag) is not a free spot.
        if (ca.bradj.questown.mc.Compat.isSolid(state)) {
            return false;
        }
        if (!level.isUnobstructed(state, pos, CollisionContext.empty())) {
            return false;
        }
        FluidState fluidState = state.getFluidState();
        return !fluidState.is(FluidTags.WATER) && !fluidState.is(FluidTags.LAVA) && !state.is(Blocks.FIRE);
    }

    public static boolean isCampfireSleeper(UUID uuid) {
        return campfireSleepers.contains(uuid);
    }

    public static int getCampfireSleeperCount() {
        return campfireSleepers.size();
    }

    public static void onWake(ServerPlayer player) {
        UUID uuid = player.getUUID();
        ca.bradj.questown.QT.JOB_LOGGER.dev(
                "[campfire-sleep] onWake fired player={} dayTime={} isDay={}",
                player.getGameProfile().getName(),
                player.level().getDayTime() % 24000L, player.level().isDay()
        );
        campfireSleepers.remove(uuid);
        BlockPos headPos = sleepPositions.remove(uuid);
        if (headPos != null) {
            // There is no bed to respawn at, so set a forced spawn (as /spawnpoint does).
            player.setRespawnPosition(player.level().dimension(), headPos, player.getYRot(), true, false);
        }
        // The campfire stays lit: it guides the player back, and sleeping needs it lit.
        campfirePositions.remove(uuid);
        sleepingFlagPositions.remove(uuid);
        // TODO: Waking counted for the helper chicken's sleep lesson at this flag. For its implementation see #409, #410, #411 and #412.
    }

}
