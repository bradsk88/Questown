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

    /**
     * The job whose work this is, or null when any job may continue it: a
     * fresh or seeded state, or one written without a job.
     */
    private final @Nullable JobID job;

    private State(
            int processingState,
            int ingredientCounts,
            int workLeft,
            @Nullable JobID job
    ) {
        this.processingState = processingState;
        this.ingredientCount = ingredientCounts;
        this.workLeft = workLeft;
        this.job = job;
    }

    public static State fresh() {
        return new State(0, 0, 0, null);
    }

    public static State freshAtState(int s) {
        return new State(s, 0, 0, null);
    }

    /**
     * Whether {@code job} may work a block in {@code state}. A block with no
     * state, or whose state names no job, is open to every job.
     */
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
        return new State(s, ingredientCount, workLeft, job);
    }

    public State setWorkLeft(int newVal) {
        return new State(processingState, ingredientCount, newVal * 10, job);
    }

    private State internalSetWorkLeft(int newVal) {
        return new State(processingState, ingredientCount, newVal, job);
    }

    public State setCount(int count) {
        return new State(processingState, count, workLeft, job);
    }

    /**
     * This state as {@code worker}'s work, so other jobs leave the block
     * alone. A fresh state names no job: any job may start it.
     */
    public State workedBy(JobID worker) {
        if (isFresh()) {
            return fresh();
        }
        return new State(processingState, ingredientCount, workLeft, worker);
    }

    public @Nullable JobID job() {
        return job;
    }

    private boolean isOpenTo(JobID worker) {
        return job == null || job.equals(worker);
    }

    @Override
    public String toString() {
        return "State{" +
                "processingState=" + processingState +
                ", ingredientCount=" + ingredientCount +
                ", workLeft=" + (0.1f * workLeft) +
                ", job=" + job +
                '}';
    }

    public String toShortString() {
        return "[" +
                "state=" + processingState +
                ", ingCount=" + ingredientCount +
                ", workLeft=" + (0.1f * workLeft) +
                (job == null ? "" : ", job=" + job) +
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

    /** Whether no work has been done here, whichever job last worked it. */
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
                && Objects.equals(job, state.job);
    }

    @Override
    public int hashCode() {
        return Objects.hash(processingState, ingredientCount, workLeft, job);
    }
}
