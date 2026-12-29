package ca.bradj.questown.town.needs;

import ca.bradj.questown.jobs.JobID;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** The tool a resting villager's jobs wait on: downtime clears its shown need, so its Status names the tool instead. */
public final class RestingToolNeed {

    private RestingToolNeed() {
    }

    /** The tool key to name, or null when one of the villager's jobs can run now, or none waits on a tool. */
    public static @Nullable String pick(
            Map<String, Set<JobID>> toolKeyJobs,
            Collection<JobID> runnableJobs,
            Predicate<JobID> unlocked
    ) {
        if (runnableJobs.stream().anyMatch(unlocked)) {
            return null;
        }
        return toolKeyJobs.entrySet().stream()
                .filter(e -> e.getValue().stream().anyMatch(unlocked))
                .map(Map.Entry::getKey)
                .sorted()
                .findFirst()
                .orElse(null);
    }

    /** The key a gate reason waits on when it is a tool and not an ingredient, else null. */
    public static @Nullable String toolKey(GateReason reason) {
        if (reason instanceof GateReason.Blocked b && b.missingIngredients().isEmpty() && !b.missingTools().isEmpty()) {
            return b.missingTools().get(0);
        }
        return null;
    }
}
