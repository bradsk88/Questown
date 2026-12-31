package ca.bradj.questown.integration.jobs;

import java.util.function.Function;

/** Takes a replacement for an item check and applies it. */
public interface ReplacesItemChecks<ITEM> {
    void replace(Function<ItemCheck<ITEM>, ItemCheck<ITEM>> replace);
}
