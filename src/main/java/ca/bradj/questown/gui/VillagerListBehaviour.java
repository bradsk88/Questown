package ca.bradj.questown.gui;

import net.minecraft.network.FriendlyByteBuf;

/**
 * How the town's villager list behaves: whether it shows the flag tabs, what
 * its cards show and open, and how the villager menus it opens behave.
 */
public record VillagerListBehaviour(
        boolean showsFlagTabs,
        Cards cards,
        VillagerMenuBehaviour villagerMenus
) {

    /** What each villager's card shows, and what a click on it opens. */
    public enum Cards {
        /** The villager's status; a click opens its menus, its job icon the job. */
        STATUS,
        /** The change-profession icon; a click opens that villager's change-profession tab. */
        CHANGE_PROFESSION
    }

    public static final VillagerListBehaviour STATUS = new VillagerListBehaviour(
            true, Cards.STATUS, VillagerMenuBehaviour.DEFAULT
    );

    public static final VillagerListBehaviour CHANGE_PROFESSION =
            new VillagerListBehaviour(
                    false,
                    Cards.CHANGE_PROFESSION,
                    new VillagerMenuBehaviour(
                            false, ProfessionChoices.PROMISED_OR_RANDOM
                    )
            );

    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(showsFlagTabs);
        buf.writeEnum(cards);
        villagerMenus.write(buf);
    }

    public static VillagerListBehaviour read(FriendlyByteBuf buf) {
        return new VillagerListBehaviour(
                buf.readBoolean(),
                buf.readEnum(Cards.class),
                VillagerMenuBehaviour.read(buf)
        );
    }
}
