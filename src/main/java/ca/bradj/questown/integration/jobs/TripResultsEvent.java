package ca.bradj.questown.integration.jobs;

import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** The items a job just produced, before the villager takes them. {@code reroll} produces a fresh set. */
public record TripResultsEvent(
        @Nullable TownFlagBlockEntity flag,
        ServerLevel level,
        Supplier<Iterable<MCHeldItem>> reroll
) {
}
