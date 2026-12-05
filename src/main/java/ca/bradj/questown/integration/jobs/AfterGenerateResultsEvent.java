package ca.bradj.questown.integration.jobs;

import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import com.google.common.collect.ImmutableList;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Fires after a job generates the items it produced, before the villager takes them. {@code results} is the
 * current set; pass {@code replaceResults} a new one to change it. {@code reroll} generates a fresh set.
 */
public record AfterGenerateResultsEvent(
        @Nullable TownFlagBlockEntity flag,
        ServerLevel level,
        ImmutableList<MCHeldItem> results,
        Supplier<Iterable<MCHeldItem>> reroll,
        Consumer<Iterable<MCHeldItem>> replaceResults
) {
}
