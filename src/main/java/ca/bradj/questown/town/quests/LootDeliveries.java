package ca.bradj.questown.town.quests;

import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Lets code outside the quest system react to an item about to count toward the town's LOOT quests. */
public final class LootDeliveries {

    @FunctionalInterface
    public interface Listener {
        void beforeDelivery(TownFlagBlockEntity flag, MCTownItem item);
    }

    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private LootDeliveries() {
    }

    public static void register(Listener listener) {
        if (!LISTENERS.contains(listener)) {
            LISTENERS.add(listener);
        }
    }

    public static void beforeDelivery(TownFlagBlockEntity flag, MCTownItem item) {
        LISTENERS.forEach(l -> l.beforeDelivery(flag, item));
    }
}
