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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Downtime that does something: sit on a seating marker for a while, chosen by {@link RecreationChooser}.
 * When it picks plain wandering, the town's random walk ({@link RandomShortLivedWorkSpot}) takes over
 * until that spot times out.
 */
public class RecreationWorkSpot extends JobPhaseModifier {

    static final String ACTIVITY = "questown:recreation_activity";
    static final String TARGET = "questown:recreation_target";
    static final String SEAT = "questown:recreation_seat";
    static final String STARTED = "questown:recreation_started";
    static final String UNTIL = "questown:recreation_until";
    static final String WANDER_UNTIL = "questown:recreation_wander_until";

    // A downtime spell lasts MaxDowntimeTicks (1000 by default), so several of these fit in one.
    static final long SIT_FOR = 300;
    /** A villager that can't reach its seat in this long gives up and picks again. */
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
        if (!step(event.villagerData(), event.position(), ctx)) {
            wander.beforeTick(event);
        }
        // A spell can end (and a new one start) without this rule's own stand-up, so a villager sits
        // only while it holds a seat it has reached.
        if (claimedSeat(event.villagerData()) == null || event.villagerData().get(UNTIL) == null) {
            ctx.standUp();
        }
    }

    @Override
    public void beforeFindJobSite(BeforeFindJobSiteEvent event) {
        super.beforeFindJobSite(event);
        BlockPos target = pos(event.unsafeVillagerData().get(TARGET));
        if (target == null) {
            wander.beforeFindJobSite(event);
            return;
        }
        event.applyWorkspotOverride().accept(WithReason.always(target, "Recreation"));
    }

    @Override
    public void beforeMaxTicksJobChange(BeforeMaxTicksJobChangeEvent ctx) {
        super.beforeMaxTicksJobChange(ctx);
        clear(ctx.unsafeVillagerData());
        wander.beforeMaxTicksJobChange(ctx);
    }

    /** Advances the villager's sit by a tick. False when it is wandering instead. */
    static boolean step(UnsafeVillagerData data, BlockPos position, RecreationContext ctx) {
        if (data.get(RandomShortLivedWorkSpot.DATA_KEY_WORKSPOT_OVERRIDE) != null && data.get(ACTIVITY) == null) {
            return false;
        }
        String activityName = data.get(ACTIVITY);
        String wanderUntil = data.get(WANDER_UNTIL);
        if (activityName == null && wanderUntil != null && ctx.now() < Long.parseLong(wanderUntil)) {
            return false;
        }
        if (activityName == null) {
            return start(data, ctx);
        }
        BlockPos target = pos(data.get(TARGET));
        @Nullable Seat seat = seat(data.get(SEAT));
        String until = data.get(UNTIL);
        if (until == null) {
            arriveOrGiveUp(data, position, ctx, target, seat);
            return true;
        }
        if (seat != null && !ctx.isStillASeat(seat.pos())) {
            end(data, ctx);
            return true;
        }
        if (ctx.now() >= Long.parseLong(until)) {
            end(data, ctx);
        }
        return true;
    }

    private static boolean start(UnsafeVillagerData data, RecreationContext ctx) {
        Optional<RecreationChooser.Plan> plan = RecreationChooser.choose(
                ctx.sites(), ctx.claimedSeats(), ctx::random
        );
        QT.JOB_LOGGER.dev("[recreation] chose {} (claimed seats {})",
                plan.map(p -> p.activity() + " at " + p.target().toShortString()).orElse("WANDER"),
                ctx.claimedSeats());
        if (plan.isEmpty()) {
            data.write(WANDER_UNTIL, Long.toString(ctx.now() + WANDER_FOR));
            return false;
        }
        data.write(ACTIVITY, plan.get().activity().name());
        data.write(TARGET, Long.toString(plan.get().target().asLong()));
        data.write(STARTED, Long.toString(ctx.now()));
        if (plan.get().seat() != null) {
            data.write(SEAT, writeSeat(plan.get().seat()));
        }
        return true;
    }

    private static void arriveOrGiveUp(
            UnsafeVillagerData data,
            BlockPos position,
            RecreationContext ctx,
            BlockPos target,
            @Nullable Seat seat
    ) {
        // The same closeness that makes a downtime villager stand still (DeclarativeJob.shouldStandStill).
        if (Jobs.isCloseTo(position, target)) {
            QT.JOB_LOGGER.dev("[recreation] arrived to sit at {}", position.toShortString());
            data.write(UNTIL, Long.toString(ctx.now() + SIT_FOR));
            if (seat != null) {
                ctx.sit(seat);
            }
            return;
        }
        String started = data.get(STARTED);
        if (started != null && ctx.now() - Long.parseLong(started) >= GIVE_UP_WALKING) {
            QT.JOB_LOGGER.dev("[recreation] gave up walking to {}; at {}", target.toShortString(), position.toShortString());
            clear(data);
        }
    }

    private static void end(UnsafeVillagerData data, RecreationContext ctx) {
        clear(data);
        ctx.standUp();
    }

    static void clear(UnsafeVillagerData data) {
        data.clear(ACTIVITY);
        data.clear(TARGET);
        data.clear(SEAT);
        data.clear(STARTED);
        data.clear(UNTIL);
        data.clear(WANDER_UNTIL);
    }

    /** True when the villager's recreation target is not the job site it is walking to. */
    public static boolean hasTargetChanged(UnsafeVillagerData data, @Nullable BlockPos jobSite) {
        BlockPos target = pos(data.get(TARGET));
        return target != null && !target.equals(jobSite);
    }

    /** The seat a villager sits on or is walking to, or null. */
    public static @Nullable BlockPos claimedSeat(UnsafeVillagerData data) {
        Seat s = seat(data.get(SEAT));
        return s == null ? null : s.pos();
    }

    private static @Nullable BlockPos pos(@Nullable String s) {
        return s == null || s.isEmpty() ? null : BlockPos.of(Long.parseLong(s));
    }

    private static String writeSeat(Seat s) {
        return s.pos().asLong() + "," + s.height().name() + "," + s.facing().getName() + "," + s.approach().asLong();
    }

    private static @Nullable Seat seat(@Nullable String s) {
        if (s == null || s.isEmpty()) {
            return null;
        }
        String[] parts = s.split(",");
        BlockPos pos = BlockPos.of(Long.parseLong(parts[0]));
        BlockPos approach = parts.length > 3 ? BlockPos.of(Long.parseLong(parts[3])) : pos;
        return new Seat(pos, Seat.Height.valueOf(parts[1]), Direction.byName(parts[2]), approach);
    }
}
