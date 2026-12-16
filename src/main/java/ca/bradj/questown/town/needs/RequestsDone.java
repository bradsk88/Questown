package ca.bradj.questown.town.needs;

import java.util.Collection;

/** Whether an idle villager's requests are all stocked, so it says so and shows no bubble. An open request it can't fill keeps it from being done. Support jobs don't count. */
public final class RequestsDone {

    private RequestsDone() {
    }

    /**
     * One of the villager's unlocked jobs.
     *
     * @param answersOpenRequest    it makes something an unpaused request wants
     * @param answersStockedRequest it makes something only a paused request wants
     * @param makesNothing          a support job (fuel, extract, stock, display)
     */
    public record JobView(
            boolean answersOpenRequest,
            boolean answersStockedRequest,
            boolean makesNothing
    ) {
    }

    /** The board has requests, but none for anything this villager makes, so the board keeps it idle. Support jobs don't count. */
    public static boolean notAsked(Collection<JobView> jobs, boolean boardHasRequests) {
        if (!boardHasRequests) {
            return false;
        }
        boolean makesSomething = false;
        for (JobView j : jobs) {
            if (j.makesNothing()) {
                continue;
            }
            if (j.answersOpenRequest() || j.answersStockedRequest()) {
                return false;
            }
            makesSomething = true;
        }
        return makesSomething;
    }

    public static boolean allDone(Collection<JobView> jobs) {
        boolean fillsStocked = false;
        for (JobView j : jobs) {
            if (j.makesNothing()) {
                continue;
            }
            if (j.answersOpenRequest()) {
                return false;
            }
            fillsStocked |= j.answersStockedRequest();
        }
        return fillsStocked;
    }
}
