package ca.bradj.questown.jobs;

import ca.bradj.questown.QT;
import ca.bradj.questown.jobs.declarative.AbstractWorldInteraction;
import ca.bradj.questown.jobs.declarative.Preferred;
import ca.bradj.questown.jobs.declarative.WithReason;
import ca.bradj.questown.jobs.production.ProductionStatus;
import ca.bradj.questown.mc.Util;
import com.google.common.collect.ImmutableList;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Supplier;

public class JobLogic<EXTRA, TOWN, POS> {

    /** Extra ticks the stuck-job watchdog waits while a job is extracting, so a trip's product is extracted before the job is handed off. */
    static final long EXTRACT_GRACE_TICKS = 200;
    private long extractingTicks = 0;

    private int worked = 0;
    private int ticksWithoutNextJob = 0;

    public boolean hasWorkedRecently() {
        return worked > 0;
    }

    public boolean isWrappingUp() {
        return wrappingUp;
    }

    public @Nullable WorkPosition<POS> workSpot() {
        return workSpot;
    }

    public interface JLWorld<EXTRA, TOWN, POS> {
        void changeJob(JobID id);

        /** Whether {@code id} may start now: it can always start, or it finishes before evening. */
        boolean fitsInDay(JobID id);

        WorkPosition<POS> getWorkSpot();

        boolean tryGrabbingInsertedSupplies();

        boolean tryDropLoot();

        /** The villager holds work output, which it takes to storage before the job hands off. */
        boolean holdsWorkOutput();

        boolean isHungry();

        void tryGetSupplies();

        Map<Integer, Collection<WorkPosition<POS>>> listAllWorkSpots();

        void setLookTarget(POS position);

        void registerHeldItemsAsFoundLoot();

        AbstractWorldInteraction<EXTRA, POS, ?, ?, TOWN> getHandle();

        void changeToNextJob();

        boolean setWorkLeftAtFreshState(int workRequiredAtFirstState);

        void clearInsertedSupplies();

        void tryExtractWithNoItem();

        void registerUnmetNeeds(
                ProductionStatus status,
                @Nullable POS workspot,
                int timesInserted
        );

        int timesInserted();

        void registerUnmetRooms();
    }

    private WorkPosition<POS> workSpot;

    public boolean isGrabbingInsertedSupplies() {
        return grabbingInsertedSupplies;
    }

    private boolean grabbingInsertedSupplies;
    private boolean grabbedInsertedSupplies;
    private boolean wrappingUp;
    private int ticksSinceStart;
    private int noSuppliesTicks;

    private boolean settingUp = true;

    public record JobDetails(
            int maxState,
            @Nullable Integer workRequiredAtFirstState,
            int workPause
    ) {
    }

    public void tick(
            EXTRA extra,
            Supplier<ProductionStatus> computeState,
            JobID entityCurrentJob,
            boolean isEntityInJobSite,
            boolean isSeekingWork,
            boolean hasInsertedAtLeastOneIngredient,
            boolean hasAnyItems,
            ExpirationRules expiration,
            JobDetails details,
            JLWorld<EXTRA, TOWN, POS> worldBeforeTick,
            BiFunction<TOWN, POS, Integer> getState,
            int workRecently

    ) {
        if (!hasAnyItems && computeState.get().isDroppingLoot()) {
            worldBeforeTick.changeToNextJob();
            return;
        }

        if (ticksWithoutNextJob > 500) { // TODO: Config
            QT.JOB_LOGGER.debug(
                    "{} gave up waiting for different work after {} ticks ({})",
                    entityCurrentJob.rootId(),
                    ticksWithoutNextJob,
                    entityCurrentJob.jobId()
            );
            // TODO: Visual indicator that something is wrong
            worldBeforeTick.changeJob(expiration.noSuppliesFallbackFn().apply(entityCurrentJob));
            return;
        }

        this.ticksSinceStart++;
        ProductionStatus status = computeState.get();

        if (ticksSinceStart % 200 == 0 && status.isExtractingProduct()) {
            // This is for handling villagers who get stuck as work seekers
            worldBeforeTick.registerUnmetNeeds(
                    status, Util.orNull(workSpot, WorkPosition::jobBlock),
                    worldBeforeTick.timesInserted()
            );
        }

        if (status.isDroppingLoot() && worldBeforeTick.tryDropLoot()) {
            this.workSpot = null;
            redecideIfHungry(worldBeforeTick, entityCurrentJob);
            return;
        }

        if (ImmutableList.of(
                ProductionStatus.NO_SUPPLIES,
                ProductionStatus.NO_JOBSITE
        ).contains(status)) {
            noSuppliesTicks++;
        } else if (status.isWorkingOnProduction() && workSpot == null) {
            noSuppliesTicks++;
        } else {
            noSuppliesTicks = 0;
        }

        if (setup(details.workRequiredAtFirstState(), worldBeforeTick)) {
            return;
        }
        worked = Math.max(0, worked - 1);
        if (this.grabbingInsertedSupplies) {
            boolean insertedAny = worldBeforeTick.timesInserted() > 0;
            if (worldBeforeTick.tryGrabbingInsertedSupplies()) {
                this.grabbingInsertedSupplies = false;
                this.grabbedInsertedSupplies = true;
                worldBeforeTick.clearInsertedSupplies();
                // The extract hooks finish the job (a diner's meal): run them once, and only after something was put in.
                if (insertedAny) {
                    worldBeforeTick.tryExtractWithNoItem();
                }
            }
            return;
        }

        if (this.grabbedInsertedSupplies) {
            worldBeforeTick.changeToNextJob();
            ticksWithoutNextJob++;
            return;
        }

        WorkPosition<POS> workSpot = worldBeforeTick.getWorkSpot();
        // A job waiting on a timer is mid-cycle; don't re-create it. Extraction gets a grace window.
        extractingTicks = status.isExtractingProduct() ? extractingTicks + 1 : 0;
        boolean inExtractGrace = extractingTicks > 0 && extractingTicks <= EXTRACT_GRACE_TICKS;
        if (workSpot == null && !status.isWaitingForTimers() && !inExtractGrace
                && this.ticksSinceStart > expiration.maxTicks()) {
            JobID fbJov = expiration.maxTicksFallbackFn()
                                    .apply(entityCurrentJob);
            // A fallback to the same job still goes through the board, which may have something more urgent.
            boolean sameJob = fbJov.equals(entityCurrentJob);
            if (sameJob || !worldBeforeTick.fitsInDay(fbJov)) {
                // The fallback must still respect the day rule.
                QT.JOB_LOGGER.debug(
                        "Reached max ticks for {}. Fallback {} {}; asking the board.",
                        entityCurrentJob, fbJov, sameJob ? "is the same job" : "won't fit in the day"
                );
                worldBeforeTick.changeToNextJob();
                // If the board keeps this job, wait a full window before asking again.
                this.ticksSinceStart = 0;
                return;
            }
            QT.JOB_LOGGER.debug(
                    "Reached max ticks for {}. Falling back to {}.",
                    entityCurrentJob, fbJov
            );
            worldBeforeTick.changeJob(fbJov);
            return;
        }
//        world.clearWorkSpot("Cleared before trying work");

        long maxNoSupplyTicks = expiration.maxInitialTicksWithoutSuppliesOrJobSite();
        if (hasInsertedAtLeastOneIngredient) {
            maxNoSupplyTicks = expiration.maxTicksWithoutSuppliesOrJobSite();
        }

        if (noSuppliesTicks > maxNoSupplyTicks) {
            QT.JOB_LOGGER.debug(
                    "{} gave up waiting for ingredients after {} ticks (job: {}, status: {}, workSpot: {}, inJobSite: {}, inserted: {}, spotsByState: {})",
                    entityCurrentJob.rootId(),
                    noSuppliesTicks,
                    entityCurrentJob.jobId(),
                    status,
                    workSpot,
                    isEntityInJobSite,
                    worldBeforeTick.timesInserted(),
                    worldBeforeTick.listAllWorkSpots()
            );
            this.grabbingInsertedSupplies = true;
            if (status == ProductionStatus.NO_SUPPLIES) {
                worldBeforeTick.registerUnmetNeeds(
                        status,
                        Util.orNull(workSpot, WorkPosition::jobBlock),
                        worldBeforeTick.timesInserted()
                );
            } else if (status == ProductionStatus.NO_JOBSITE) {
                worldBeforeTick.registerUnmetRooms();
            }
            return;
        }

        if (isEntityInJobSite && status.isWorkingOnProduction()) {
            doTryWorking(
                    extra,
                    status.getProductionState(details.maxState()),
                    isSeekingWork,
                    worldBeforeTick,
                    getState,
                    details.workPause,
                    workRecently
            );
        }

        if (status.isDroppingLoot() && worldBeforeTick.tryDropLoot()) {
            this.workSpot = null;
            redecideIfHungry(worldBeforeTick, entityCurrentJob);
            return;
        }

        if (wrappingUp) {
            if (worldBeforeTick.holdsWorkOutput()) {
                // Holding output: carry on as a fresh cycle, which takes it to a chest.
                wrappingUp = false;
                return;
            }
            // TODO: Check if all special rules were leveraged.
            //  If not, spit an error into the console to help with debugging.
            // A finished cycle hands off; it doesn't fetch supplies for another one.
            worldBeforeTick.changeToNextJob();
            ticksWithoutNextJob++;
            return;
        }
        worldBeforeTick.tryGetSupplies();
    }

    protected boolean setup(
            @Nullable Integer workRequiredAtFirstState,
            JLWorld<EXTRA, TOWN, POS> worldBeforeTick
    ) {
        if (!settingUp) {
            return false;
        }
        if (workRequiredAtFirstState != null && workRequiredAtFirstState != 0) {
            if (worldBeforeTick.setWorkLeftAtFreshState(workRequiredAtFirstState)) {
                settingUp = false;
                return true;
            }
        }
        return false;
    }

    // TODO: Phase out this function by extracting "getWorkspots" and "handleWorkOutput"
    private WithReason<Boolean> doTryWorking(
            EXTRA extra,
            int productionState,
            boolean isSeekingWork,
            JLWorld<EXTRA, TOWN, POS> world,
            BiFunction<TOWN, POS, Integer> getState,
            int workPause,
            int workedRecently
    ) {
        // TODO: Update listAllWorkSpots to actually find "rich" workspots (an
        //  implemntation of WorkSpot) which have the block name to help with debugging
        Map<Integer, Collection<WorkPosition<POS>>> workSpots = world.listAllWorkSpots();

        Collection<WorkPosition<POS>> workSpot1 = workSpots.get(productionState);
        if (workSpot1 == null) {
            String problem = "Worker somehow has different status than all existing work spots";
//            QT.JOB_LOGGER.error("{}. This is probably a bug.", problem);
            return WithReason.unformatted(null, problem);
        }
        Preferred<WorkPosition<POS>> allSpots = new Preferred<>(this.workSpot, workSpot1);

        if (allSpots.isEmpty()) {
            return WithReason.unformatted(null, "No workspots");
        }

        WorkOutput<TOWN, WorkPosition<POS>> work = world.getHandle().tryWorking(extra, allSpots);
        this.setWorkSpot(work.spot());
        if (work.worked()) {
            this.worked = workedRecently + workPause;
            world.setLookTarget(work.spot().jobBlock());
            boolean hasWork = !isSeekingWork;
            Integer stateAfterWork = getState.apply(work.town(), work.spot().jobBlock());
            boolean finishedWork = productionState > 0 && stateAfterWork.equals(0);
            if (hasWork && finishedWork) {
                if (!wrappingUp) {
                    world.registerHeldItemsAsFoundLoot(); // TODO: Is this okay for every job to do?
                }
                wrappingUp = true;
            }
        }
        return WithReason.unformatted(wrappingUp, "If worked");
    }

    /**
     * A deposit is when a hungry villager re-decides, so it goes to eat. A
     * diner is already eating.
     */
    private void redecideIfHungry(
            JLWorld<EXTRA, TOWN, POS> world,
            JobID currentJob
    ) {
        if (!world.isHungry() || DiningStages.isDiner(currentJob)) {
            return;
        }
        world.changeToNextJob();
    }

    protected void setWorkSpot(WorkPosition<POS> spot) {
        if (workSpot != null && workSpot.equals(spot)) {
            return;
        }
        QT.JOB_LOGGER.debug("Villager is targeting workspot {}", spot);
        this.workSpot = spot;
    }
}
