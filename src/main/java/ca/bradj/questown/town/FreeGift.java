package ca.bradj.questown.town;

import ca.bradj.questown.QT;
import ca.bradj.questown.Questown;
import ca.bradj.questown.mc.Compat;
import com.google.common.collect.ImmutableList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/**
 * The gift a new town claims once from the flag's gift tab. Its stacks come
 * from the {@link #CONTENTS_TABLE} loot table, rolled once for the tab and
 * again for the claim, so the table should give the same stacks every roll.
 * The stacks go into the town's containers when those have an empty slot for
 * every stack, and otherwise to the claiming player.
 */
public final class FreeGift {

    public static final ResourceLocation CONTENTS_TABLE =
            Questown.ResourceLocation("gameplay/free_gift");

    /** Whether the town can claim its gift now. */
    public enum Availability {
        OFFERED,
        NOT_OFFERED,
        CLAIMED
    }

    public enum Outcome {
        ALREADY_CLAIMED("message.questown.free_gift.only_once"),
        NOT_OFFERED("message.questown.free_gift.not_offered"),
        NO_CONTENTS("message.questown.free_gift.empty"),
        CONTAINERS("message.questown.free_gift.claimed_container"),
        PLAYER("message.questown.free_gift.claimed_inventory");

        private final String messageKey;

        Outcome(String messageKey) {
            this.messageKey = messageKey;
        }

        /** The chat line telling the claiming player what happened. */
        public String messageKey() {
            return messageKey;
        }

        public boolean claimed() {
            return this == CONTAINERS || this == PLAYER;
        }
    }

    private FreeGift() {
    }

    /** Rolls the gift's stacks from its loot table. */
    public static ImmutableList<ItemStack> roll(ServerLevel level) {
        if (!Compat.hasLootTable(level, CONTENTS_TABLE)) {
            QT.FLAG_LOGGER.error(
                    "Free gift loot table {} is missing: the gift is empty",
                    CONTENTS_TABLE
            );
            return ImmutableList.of();
        }
        LootTable table = Compat.lootTable(level, CONTENTS_TABLE);
        LootContext ctx = new LootContext.Builder(level)
                .create(LootContextParamSets.EMPTY);
        return ImmutableList.copyOf(table.getRandomItems(ctx));
    }

    /**
     * Places the gift. A gift with no stacks is not claimed, so a fixed loot
     * table can still be claimed later.
     */
    public static Outcome claim(
            Availability availability,
            List<ItemStack> gift,
            Collection<? extends Container> containers,
            Consumer<ItemStack> player
    ) {
        if (availability == Availability.CLAIMED) {
            return Outcome.ALREADY_CLAIMED;
        }
        if (availability == Availability.NOT_OFFERED) {
            return Outcome.NOT_OFFERED;
        }
        if (gift.isEmpty()) {
            return Outcome.NO_CONTENTS;
        }
        if (emptySlots(containers) >= gift.size()) {
            fillEmptySlots(containers, gift);
            return Outcome.CONTAINERS;
        }
        gift.forEach(stack -> player.accept(stack.copy()));
        return Outcome.PLAYER;
    }

    private static int emptySlots(Collection<? extends Container> containers) {
        int empty = 0;
        for (Container c : containers) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                if (c.getItem(i).isEmpty()) {
                    empty++;
                }
            }
        }
        return empty;
    }

    private static void fillEmptySlots(
            Collection<? extends Container> containers,
            List<ItemStack> gift
    ) {
        Iterator<ItemStack> unplaced = gift.iterator();
        for (Container c : containers) {
            int size = c.getContainerSize();
            for (int i = 0; i < size && unplaced.hasNext(); i++) {
                if (c.getItem(i).isEmpty()) {
                    c.setItem(i, unplaced.next().copy());
                }
            }
            c.setChanged();
        }
    }
}
