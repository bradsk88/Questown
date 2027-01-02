package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.QT;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.Claim;
import ca.bradj.questown.town.interfaces.ImmutableWorkStateContainer;
import ca.bradj.questown.town.workstatus.State;
import com.google.common.collect.ImmutableMap;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * One job's view of a work status store. Every state the job writes names
 * the job, and a block whose progress names another job can't be claimed,
 * so jobs whose steps line up never finish each other's work.
 */
record JobScopedWorkStatuses<POS, TOWN>(
        ImmutableWorkStateContainer<POS, TOWN> store,
        JobID job
) implements ImmutableWorkStateContainer<POS, TOWN> {

    /** Whether the progress stored at {@code pos} leaves it free for {@code job}. */
    static <POS> boolean isOpenTo(
            ImmutableWorkStateContainer<POS, ?> store,
            POS pos,
            JobID job
    ) {
        return State.isOpenTo(store.getJobBlockState(pos), job);
    }

    @Override
    public @Nullable State getJobBlockState(POS bp) {
        return store.getJobBlockState(bp);
    }

    @Override
    public ImmutableMap<POS, State> getAll() {
        return store.getAll();
    }

    @Override
    public TOWN setJobBlockState(
            POS bp,
            State bs
    ) {
        return store.setJobBlockState(bp, stamped(bp, bs));
    }

    @Override
    public TOWN setJobBlockStateWithTimer(
            POS bp,
            State bs,
            int ticksToNextState
    ) {
        return store.setJobBlockStateWithTimer(
                bp, stamped(bp, bs), ticksToNextState
        );
    }

    private State stamped(
            POS bp,
            State bs
    ) {
        JobID previous = bs.job();
        if (previous != null && !previous.equals(job)) {
            QT.logBug("{} wrote over {}'s progress at {}", job, previous, bp);
        }
        return bs.workedBy(job);
    }

    @Override
    public TOWN clearState(POS bp) {
        return store.clearState(bp);
    }

    @Override
    public boolean claimSpot(
            POS bp,
            Claim claim
    ) {
        return store.claimSpot(bp, claim);
    }

    @Override
    public void clearClaim(POS position) {
        store.clearClaim(position);
    }

    @Override
    public boolean canClaim(
            POS position,
            Supplier<Claim> makeClaim
    ) {
        return isOpenTo(store, position, job)
                && store.canClaim(position, makeClaim);
    }
}
