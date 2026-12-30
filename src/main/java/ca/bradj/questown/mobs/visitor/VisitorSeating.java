package ca.bradj.questown.mobs.visitor;

import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mc.Util;
import ca.bradj.questown.town.SeatedPose;
import ca.bradj.questown.town.recreation.RecreationSiteScanner;
import ca.bradj.questown.town.recreation.SeatedGaze;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * A villager's seat: sitting down, getting up, and where it looks while
 * seated.
 */
final class VisitorSeating {

    private final VisitorMobEntity villager;
    private final Consumer<Boolean> syncSeated;

    // The pose request is reset every tick, so this is the record.
    private @Nullable SeatedPose seat;
    private long glanceUntil;
    private float glanceYaw;

    VisitorSeating(VisitorMobEntity villager, Consumer<Boolean> syncSeated) {
        this.villager = villager;
        this.syncSeated = syncSeated;
    }

    boolean isSitting() {
        return seat != null;
    }

    /**
     * Sitting down aims the head along the seat once; after that the head is
     * free to gaze.
     */
    void sitOn(SeatedPose pose) {
        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        villager.getBrain().eraseMemory(MemoryModuleType.PATH);
        boolean sittingDown = seat == null;
        seat = pose;
        syncSeated.accept(true);
        villager.setPos(
                pose.place().getX() + 0.5D,
                pose.feetY(),
                pose.place().getZ() + 0.5D
        );
        villager.setYRot(pose.yRot());
        villager.setYBodyRot(pose.yRot());
        if (sittingDown) {
            villager.setYHeadRot(pose.yRot());
        }
        villager.setDeltaMovement(Vec3.ZERO);
        villager.noPhysics = true;
    }

    void standUp() {
        if (seat == null) {
            return;
        }
        BlockPos spot = standingSpot(seat);
        seat = null;
        villager.noPhysics = false;
        syncSeated.accept(false);
        villager.setPos(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D);
    }

    /**
     * Where the villager is saved. A seat isn't saved, so a sitter is saved
     * standing where it would get up, not inside its seat.
     */
    Vec3 savedPosition() {
        if (seat == null) {
            return villager.position();
        }
        BlockPos spot = standingSpot(seat);
        return new Vec3(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D);
    }

    /**
     * Where a villager gets up to: where it sat down from, if there's still
     * room there.
     */
    private BlockPos standingSpot(SeatedPose seat) {
        if (isStandable(seat.exit())) {
            return seat.exit();
        }
        Direction front = Direction.fromYRot(seat.yRot());
        return standingSpotBeside(seat.place(), front);
    }

    /**
     * The floor in front of the seat, else any side with room to stand, else
     * on top of the seat.
     */
    private BlockPos standingSpotBeside(BlockPos seatPos, Direction front) {
        List<Direction> order = List.of(
                front,
                front.getClockWise(),
                front.getCounterClockWise(),
                front.getOpposite()
        );
        for (Direction d : order) {
            BlockPos p = seatPos.relative(d);
            if (isStandable(p)) {
                return p;
            }
        }
        return seatPos.above();
    }

    private boolean isStandable(BlockPos pos) {
        return RecreationSiteScanner.isStandable(villager.getLevel(), pos);
    }

    /**
     * A seated villager watches whoever passes in front of it, else glances
     * about.
     */
    void gaze(ServerLevel sl) {
        if (seat == null) {
            return;
        }
        Vec3 eye = villager.getEyePosition();
        Vec3 look = SeatedGaze.pick(eye, seat.yRot(), othersEyes(sl))
                .orElseGet(() -> idleGlance(sl, eye, seat.yRot()));
        villager.getLookControl().setLookAt(look);
    }

    private List<Vec3> othersEyes(ServerLevel sl) {
        return sl.getEntitiesOfClass(
                LivingEntity.class,
                villager.getBoundingBox().inflate(SeatedGaze.RADIUS),
                this::isWorthWatching
        ).stream().map(LivingEntity::getEyePosition).toList();
    }

    private boolean isWorthWatching(LivingEntity e) {
        return e != villager && e.isAlive() && !e.isSpectator()
                && (e instanceof Player || e instanceof VisitorMobEntity);
    }

    private Vec3 idleGlance(ServerLevel sl, Vec3 eye, float seatYaw) {
        long now = Util.getTick(sl);
        if (now >= glanceUntil) {
            int roll = Compat.getRandomInt(sl, 2 * SeatedGaze.IDLE_SPREAD + 1);
            glanceYaw = SeatedGaze.idleGlance(roll);
            glanceUntil = now + 60 + Compat.getRandomInt(sl, 80);
        }
        return SeatedGaze.pointAlong(eye, seatYaw + glanceYaw);
    }
}
