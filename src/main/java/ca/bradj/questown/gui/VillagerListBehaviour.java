package ca.bradj.questown.gui;

import net.minecraft.network.FriendlyByteBuf;

/**
 * How the villager list ({@link MultiStatusMenu}) behaves: which tabs it
 * draws above it, what its cards show and open, and how
 * the change-root tab of a villager opened from it behaves. The fields are
 * separate inputs so a caller can combine them freely; the presets are
 * {@link #DEFAULT} and {@link #CHANGE_ROOT}.
 */
public record VillagerListBehaviour(
        TabStrip tabStrip,
        Cards cards,
        ChangeRootTabBehaviour changeRootTab
) {

    /** Which tabs the list draws above it. */
    public enum TabStrip {
        /** The flag menus' tabs; see {@link FlagTabs#forMenu}. */
        FLAG,
        /** A school's single tab; see {@link SchoolTabs}. */
        SCHOOL;

        /** True when the strip's tabs open the flag menus. */
        public boolean opensFlagMenus() {
            return this == FLAG;
        }
    }

    /** What each villager's card shows, and what a click on it opens. */
    public enum Cards {
        /**
         * The villager's status; a click on the card opens the villager's
         * menus, a click on its job icon opens that job's screen.
         */
        STATUS,
        /**
         * The change-root tab's icon; a click opens that villager's
         * change-root tab.
         */
        CHANGE_ROOT
    }

    public static final VillagerListBehaviour DEFAULT =
            new VillagerListBehaviour(
                    TabStrip.FLAG, Cards.STATUS, ChangeRootTabBehaviour.DEFAULT
            );

    public static final VillagerListBehaviour CHANGE_ROOT =
            new VillagerListBehaviour(
                    TabStrip.SCHOOL,
                    Cards.CHANGE_ROOT,
                    new ChangeRootTabBehaviour(
                            false, RootChoices.DISCOVERED_OR_RANDOM
                    )
            );

    void write(FriendlyByteBuf buf) {
        buf.writeEnum(tabStrip);
        buf.writeEnum(cards);
        changeRootTab.write(buf);
    }

    static VillagerListBehaviour read(FriendlyByteBuf buf) {
        return new VillagerListBehaviour(
                buf.readEnum(TabStrip.class),
                buf.readEnum(Cards.class),
                ChangeRootTabBehaviour.read(buf)
        );
    }
}
