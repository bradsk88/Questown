package ca.bradj.questown.jobs;

import ca.bradj.questown.jobs.gatherer.LootTrip;
import com.google.common.collect.ImmutableList;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

public interface ResultGenerator<T> {
    Iterable<T> generate(
            ServerLevel level,
            Collection<T> heldItems
    );

    boolean isResultAlwaysEmpty();

    /** The loot table and biome {@code generate} draws from with these held items, or null when its results aren't loot. */
    default @Nullable LootTrip trip(
            ServerLevel level,
            Collection<T> heldItems
    ) {
        return null;
    }

    static <T> ResultGenerator<T> alwaysEmpty() {
        return new ResultGenerator<>() {
            @Override
            public Iterable<T> generate(ServerLevel level, Collection<T> heldItems) {
                return ImmutableList.of();
            }

            @Override
            public boolean isResultAlwaysEmpty() {
                return true;
            }
        };
    }

    /** For result types whose own cycle yields nothing: {@code uses_special_rules} and {@code via_other_job}. */
    static <T> ResultGenerator<T> forSpecialType(String resultType) {
        if (!"via_other_job".equals(resultType)) {
            return alwaysEmpty();
        }
        return new ResultGenerator<>() {
            @Override
            public Iterable<T> generate(ServerLevel level, Collection<T> heldItems) {
                return ImmutableList.of();
            }

            @Override
            public boolean isResultAlwaysEmpty() {
                // It does produce, just through another job.
                return false;
            }
        };
    }
}
