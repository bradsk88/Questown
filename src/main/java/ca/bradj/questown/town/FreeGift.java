package ca.bradj.questown.town;

import ca.bradj.questown.Questown;
import com.google.common.collect.ImmutableList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Iterator;
import java.util.function.Consumer;

/**
 * The gift a new town claims once from the flag's gift tab. Its stacks come
 * from the {@link #CONTENTS_TABLE} loot table. They go into the town's
 * containers when those have an empty slot for every stack, and otherwise to
 * the claiming player.
 */
public final class FreeGift {

    public static final ResourceLocation CONTENTS_TABLE =
            Questown.ResourceLocation("gameplay/free_gift");

    public enum Outcome {
        ALREADY_CLAIMED("message.questown.free_gift.only_once"),
        STOREROOM("message.questown.free_gift.claimed_container"),
        PLAYER("message.questown.free_gift.claimed_inventory"),
        NOWHERE(null);

        private final @Nullable String messageKey;

        Outcome(@Nullable String messageKey) {
            this.messageKey = messageKey;
        }

        /** The chat line telling the claiming player where the gift went. */
        public @Nullable String messageKey() {
            return messageKey;
        }

        public boolean claimed() {
            return this == STOREROOM || this == PLAYER;
        }
    }

    private FreeGift() {
    }

    /**
     * Places the gift. A gift with no stacks, or with nowhere to go, is not
     * claimed, so a later claim can still place it.
     */
    public static Outcome claim(
            boolean alreadyClaimed,
            ImmutableList<ItemStack> gift,
            Collection<? extends Container> storerooms,
            @Nullable Consumer<ItemStack> player
    ) {
        if (alreadyClaimed) {
            return Outcome.ALREADY_CLAIMED;
        }
        if (gift.isEmpty()) {
            return Outcome.NOWHERE;
        }
        if (emptySlots(storerooms) >= gift.size()) {
            fillEmptySlots(storerooms, gift);
            return Outcome.STOREROOM;
        }
        if (player == null) {
            return Outcome.NOWHERE;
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
            ImmutableList<ItemStack> gift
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
