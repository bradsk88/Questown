package ca.bradj.questown.jobs.declarative;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.Claim;
import ca.bradj.questown.town.interfaces.ImmutableWorkStateContainer;
import ca.bradj.questown.town.workstatus.State;
import com.google.common.collect.ImmutableMap;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * One job's view of a work-state store. Every state the job writes carries the job as its owner, and a block
 * whose progress another job owns can't be claimed, so jobs whose steps line up never finish each other's work.
 */
record JobOwnedWorkStates<POS, TOWN>(
        ImmutableWorkStateContainer<POS, TOWN> store,
        JobID job
) implements ImmutableWorkStateContainer<POS, TOWN> {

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
        return store.setJobBlockState(bp, bs.ownedBy(job));
    }

    @Override
    public TOWN setJobBlockStateWithTimer(
            POS bp,
            State bs,
            int ticksToNextState
    ) {
        return store.setJobBlockStateWithTimer(bp, bs.ownedBy(job), ticksToNextState);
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
        return State.isOpenTo(store.getJobBlockState(position), job) && store.canClaim(position, makeClaim);
    }
}
