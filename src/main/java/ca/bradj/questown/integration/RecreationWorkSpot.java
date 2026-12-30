package ca.bradj.questown.integration;

import ca.bradj.questown.QT;
import ca.bradj.questown.integration.jobs.BeforeFindJobSiteEvent;
import ca.bradj.questown.integration.jobs.BeforeMaxTicksJobChangeEvent;
import ca.bradj.questown.integration.jobs.BeforeTickEvent;
import ca.bradj.questown.integration.jobs.JobPhaseModifier;
import ca.bradj.questown.integration.jobs.UnsafeVillagerData;
import ca.bradj.questown.jobs.Jobs;
import ca.bradj.questown.jobs.declarative.WithReason;
import ca.bradj.questown.town.recreation.RecreationChooser;
import ca.bradj.questown.town.recreation.RecreationContext;
import ca.bradj.questown.town.recreation.Seat;
import ca.bradj.questown.town.recreation.SeatClaim;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Downtime that does something: sit on a seating marker for a while, chosen
 * by {@link RecreationChooser}. When it picks plain wandering, the town's
 * random walk ({@link RandomShortLivedWorkSpot}) takes over until that spot
 * times out.
 */
public class RecreationWorkSpot extends JobPhaseModifier {

    static final String STARTED = "questown:recreation_started";
    static final String UNTIL = "questown:recreation_until";
    static final String WANDER_UNTIL = "questown:recreation_wander_until";

    // A downtime spell lasts MaxDowntimeTicks (1000 by default), so several
    // of these fit in one.
    static final long SIT_FOR = 300;
    /** A villager that can't reach its seat in this long picks again. */
    static final long GIVE_UP_WALKING = 1200;
    /**
     * After choosing to wander, how long before choosing again: as long as
     * {@code RandomShortLivedWorkSpot.RETRY_AFTER_FAILURE_TICKS}, its retry
     * when it finds no spot. Choosing scans every room, so it isn't done
     * every tick.
     */
    static final long WANDER_FOR = 100;

    private final RandomShortLivedWorkSpot wander;

    public RecreationWorkSpot(RandomShortLivedWorkSpot wander) {
        this.wander = wander;
    }

    @Override
    public void beforeTick(BeforeTickEvent event) {
        super.beforeTick(event);
        RecreationContext ctx = event.recreation().get();
        UnsafeVillagerData data = event.villagerData();
        if (!stepUnlessWandering(data, event.position(), ctx)) {
            wander.beforeTick(event);
        }
        standUpUnlessOnReachedSeat(data, ctx);
    }

    /**
     * A spell can end, and a new one start, without this rule's own
     * stand-up, so a villager sits only while it holds a seat it has
     * reached.
     */
    private static void standUpUnlessOnReachedSeat(
            UnsafeVillagerData data,
            RecreationContext ctx
    ) {
        if (SeatClaim.read(data).isEmpty() || data.get(UNTIL) == null) {
            ctx.standUp();
        }
    }

    @Override
    public void beforeFindJobSite(BeforeFindJobSiteEvent event) {
        super.beforeFindJobSite(event);
        Optional<Seat> seat = SeatClaim.read(event.unsafeVillagerData());
        if (seat.isEmpty()) {
            wander.beforeFindJobSite(event);
            return;
        }
        event.applyWorkspotOverride().accept(
                WithReason.always(seat.get().pos(), "Recreation")
        );
    }

    @Override
    public void beforeMaxTicksJobChange(BeforeMaxTicksJobChangeEvent ctx) {
        super.beforeMaxTicksJobChange(ctx);
        clear(ctx.unsafeVillagerData());
        wander.beforeMaxTicksJobChange(ctx);
    }

    /**
     * Advances the villager's sit by a tick.
     *
     * @return false when it is wandering instead
     */
    static boolean stepUnlessWandering(
            UnsafeVillagerData data,
            BlockPos position,
            RecreationContext ctx
    ) {
        Optional<Seat> seat = SeatClaim.read(data);
        if (seat.isPresent()) {
            sitOrStandUp(data, position, ctx, seat.get());
            return true;
        }
        if (isWandering(data, ctx)) {
            return false;
        }
        return tryStartSitting(data, ctx);
    }

    /** On the town's random walk, or waiting out its last choice to wander. */
    private static boolean isWandering(
            UnsafeVillagerData data,
            RecreationContext ctx
    ) {
        if (data.get(RandomShortLivedWorkSpot.DATA_KEY_WORKSPOT_OVERRIDE)
                != null) {
            return true;
        }
        String wanderUntil = data.get(WANDER_UNTIL);
        return wanderUntil != null && ctx.now() < Long.parseLong(wanderUntil);
    }

    private static void sitOrStandUp(
            UnsafeVillagerData data,
            BlockPos position,
            RecreationContext ctx,
            Seat seat
    ) {
        String until = data.get(UNTIL);
        if (until == null) {
            arriveOrGiveUp(data, position, ctx, seat);
            return;
        }
        if (!ctx.isStillASeat(seat.pos())
                || ctx.now() >= Long.parseLong(until)) {
            end(data, ctx);
        }
    }

    /** @return false when the villager wanders instead */
    private static boolean tryStartSitting(
            UnsafeVillagerData data,
            RecreationContext ctx
    ) {
        Optional<Seat> seat = RecreationChooser.choose(
                ctx.sites(), ctx.claimedSeats(), ctx::random
        );
        QT.JOB_LOGGER.dev(
                "[recreation] chose {} (claimed seats {})",
                seat.map(s -> "SIT at " + s.pos().toShortString())
                        .orElse("WANDER"),
                ctx.claimedSeats()
        );
        if (seat.isEmpty()) {
            data.write(WANDER_UNTIL, Long.toString(ctx.now() + WANDER_FOR));
            return false;
        }
        SeatClaim.write(data, seat.get());
        data.write(STARTED, Long.toString(ctx.now()));
        return true;
    }

    /**
     * Arrival uses {@link Jobs#isCloseTo}, the same closeness at which a job
     * stops walking to its site, so a villager never halts short of its
     * seat.
     */
    private static void arriveOrGiveUp(
            UnsafeVillagerData data,
            BlockPos position,
            RecreationContext ctx,
            Seat seat
    ) {
        if (Jobs.isCloseTo(position, seat.pos())) {
            QT.JOB_LOGGER.dev(
                    "[recreation] arrived to sit at {}",
                    position.toShortString()
            );
            data.write(UNTIL, Long.toString(ctx.now() + SIT_FOR));
            ctx.sit(seat);
            return;
        }
        String started = data.get(STARTED);
        if (started == null) {
            return;
        }
        if (ctx.now() - Long.parseLong(started) >= GIVE_UP_WALKING) {
            QT.JOB_LOGGER.dev(
                    "[recreation] gave up walking to {}; at {}",
                    seat.pos().toShortString(), position.toShortString()
            );
            clear(data);
        }
    }

    private static void end(UnsafeVillagerData data, RecreationContext ctx) {
        clear(data);
        ctx.standUp();
    }

    static void clear(UnsafeVillagerData data) {
        SeatClaim.clear(data);
        data.clear(STARTED);
        data.clear(UNTIL);
        data.clear(WANDER_UNTIL);
    }

    /** True when the villager's seat is not the job site it walks to. */
    public static boolean hasTargetChanged(
            UnsafeVillagerData data,
            @Nullable BlockPos jobSite
    ) {
        return SeatClaim.read(data)
                .map(seat -> !seat.pos().equals(jobSite))
                .orElse(false);
    }
}
