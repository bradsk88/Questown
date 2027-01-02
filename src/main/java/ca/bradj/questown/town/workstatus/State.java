package ca.bradj.questown.town.workstatus;

import ca.bradj.questown.QT;
import ca.bradj.questown.jobs.JobID;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.function.Function;

public class State {
    private final int processingState;
    private final int ingredientCount;

    // IMPORTANT: This value should only be modified by setWorkLeft and
    // internalSetWorkLeft so that the 10x scaling is preserved.
    private final int workLeft;

    /** The job whose work this is, or null when any job may continue it (a fresh block, or progress from before owners were kept). */
    private final @Nullable JobID owner;

    private State(
            int processingState,
            int ingredientCounts,
            int workLeft,
            @Nullable JobID owner
    ) {
        this.processingState = processingState;
        this.ingredientCount = ingredientCounts;
        this.workLeft = workLeft;
        this.owner = owner;
    }

    public static State fresh() {
        return new State(0, 0, 0, null);
    }

    public static State freshAtState(int s) {
        return new State(s, 0, 0, null);
    }

    /** Whether {@code job} may work a block in {@code state}: a block with no state, or no owner, is open to every job. */
    public static boolean isOpenTo(
            @Nullable State state,
            JobID job
    ) {
        return state == null || state.isOpenTo(job);
    }

    public static <POS> State seededOrFresh(
            Function<POS, State> getJobBlockState,
            POS pos
    ) {
        State s = getJobBlockState.apply(pos);
        if (s != null) {
            return s;
        }
        QT.JOB_LOGGER.debug("No work state stored at {}; reading it as fresh", pos);
        return freshAtState(0);
    }

    public State setProcessing(int s) {
        return new State(s, ingredientCount, workLeft, owner);
    }

    public State setWorkLeft(int newVal) {
        return new State(processingState, ingredientCount, newVal * 10, owner);
    }

    private State internalSetWorkLeft(int newVal) {
        return new State(processingState, ingredientCount, newVal, owner);
    }

    public State setCount(int count) {
        return new State(processingState, count, workLeft, owner);
    }

    /** This state as {@code job}'s work, so other jobs leave the block alone. A fresh state stays ownerless. */
    public State ownedBy(JobID job) {
        if (isFresh()) {
            return fresh();
        }
        return new State(processingState, ingredientCount, workLeft, job);
    }

    public @Nullable JobID owner() {
        return owner;
    }

    public boolean isOpenTo(JobID job) {
        return owner == null || owner.equals(job);
    }

    @Override
    public String toString() {
        return "State{" +
                "processingState=" + processingState +
                ", ingredientCount=" + ingredientCount +
                ", workLeft=" + (0.1f * workLeft) +
                ", owner=" + owner +
                '}';
    }

    public String toShortString() {
        return "[" +
                "state=" + processingState +
                ", ingCount=" + ingredientCount +
                ", workLeft=" + (0.1f * workLeft) +
                (owner == null ? "" : ", owner=" + owner) +
                ']';
    }

    public State incrProcessing() {
        return setProcessing(processingState + 1);
    }

    public State incrIngredientCount() {
        return setCount(ingredientCount + 1);
    }

    public State decrWork(
            int amountOf10
    ) {
        if (amountOf10 > 10 || amountOf10 < 1) {
            throw new IllegalArgumentException("Only 1-10 are allowed (got: " + amountOf10 + ")");
        }
        return internalSetWorkLeft(Math.max(workLeft - amountOf10, 0));
    }

    /** Whether no work has been done here: state 0, nothing inserted, no work left. The owner is not part of it. */
    public boolean isFresh() {
        return processingState == 0 && ingredientCount == 0 && workLeft == 0;
    }

    public int processingState() {
        return processingState;
    }

    public int workLeft() {
        return (int) Math.ceil(0.1f * workLeft);
    }

    public boolean hasWorkLeft() {
        return workLeft > 0.0;
    }

    public int ingredientCount() {
        return ingredientCount;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        State state = (State) o;
        return processingState == state.processingState
                && ingredientCount == state.ingredientCount
                && workLeft == state.workLeft
                && Objects.equals(owner, state.owner);
    }

    @Override
    public int hashCode() {
        return Objects.hash(processingState, ingredientCount, workLeft, owner);
    }
}
