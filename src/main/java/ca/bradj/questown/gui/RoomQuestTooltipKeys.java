package ca.bradj.questown.gui;

import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public final class RoomQuestTooltipKeys {

    public static final String BUILD = "menu.quests.room_quest";
    public static final String UPGRADE = "menu.quests.room_upgrade_quest";
    public static final String NO_STACKING = "menu.quests.store_room.no_stacking";

    private RoomQuestTooltipKeys() {
    }

    /** The tooltip for a room quest: build a room, or upgrade an existing one. */
    public static String forQuest(@Nullable ResourceLocation fromRecipe) {
        return fromRecipe == null ? BUILD : UPGRADE;
    }

    /** An extra grey line under a room quest's tooltip, or null. The first storeroom says villagers can't stack. */
    public static @Nullable String noteFor(@Nullable ResourceLocation wantedId) {
        return SpecialQuests.STORE_ROOM_SMALL.equals(wantedId) ? NO_STACKING : null;
    }
}
