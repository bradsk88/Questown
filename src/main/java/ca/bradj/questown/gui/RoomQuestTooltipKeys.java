package ca.bradj.questown.gui;

import ca.bradj.questown.town.crafting.TownCraftingRecipe;
import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public final class RoomQuestTooltipKeys {

    public static final String BUILD = "menu.quests.room_quest";
    public static final String UPGRADE = "menu.quests.room_upgrade_quest";
    public static final String NO_STACKING = "menu.quests.store_room.no_stacking";

    public static final String WELCOME_MAT =
            "menu.quests.roomblock.welcome_mat";
    public static final String JOB_BOARD = "menu.quests.roomblock.job_board";
    public static final String MINESHAFT = "menu.quests.roomblock.mineshaft";
    public static final String EMPTY_ROOM = "menu.quests.roomblock.empty_room";

    private RoomQuestTooltipKeys() {
    }

    /**
     * How to make and place a room block the crafting tab makes. Any other
     * such block is the empty room's marker.
     */
    public static String forCraftedRoomBlock(ResourceLocation wantedId) {
        if (SpecialQuests.TOWN_GATE.equals(wantedId)) {
            return WELCOME_MAT;
        }
        if (SpecialQuests.JOB_BOARD.equals(wantedId)) {
            return JOB_BOARD;
        }
        if (TownCraftingRecipe.MINESHAFT_QUEST.equals(wantedId)) {
            return MINESHAFT;
        }
        return EMPTY_ROOM;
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
