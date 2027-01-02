package ca.bradj.questown.jobs;

import ca.bradj.questown.core.VillagerUUID;
import ca.bradj.questown.jobs.declarative.DeclarativeJob;
import com.google.common.collect.ImmutableList;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * The ingredients and tools a job's work states ask for. A job with no
 * declared work states, or an unknown job, asks for none.
 */
public final class JobInputs {

    private JobInputs() {
    }

    public static ImmutableList<Ingredient> of(JobID job) {
        if (!Works.isInitialized() || !Works.ids().contains(job)) {
            return ImmutableList.of();
        }
        Job<?, ?, ?> j = ServerJobsRegistry
                .getUninitializedJob(job, VillagerUUID.random())
                .getJob();
        if (!(j instanceof DeclarativeJob dj)) {
            return ImmutableList.of();
        }
        return ImmutableList.<Ingredient>builder()
                            .addAll(dj.initialIngredients.values())
                            .addAll(dj.initialTools.values())
                            .build();
    }
}
