package ca.bradj.questown.town.entity;

import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.special.SpecialQuests;
import ca.bradj.roomrecipes.serialization.MCRoom;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;

/**
 * Whether a completed room quest already uses a room: each room quest needs
 * its own room.
 */
final class RoomClaims {

    private RoomClaims() {
    }

    /**
     * Whether {@code room}, matching {@code roomRecipes}, is already used, so
     * it cannot complete a quest for {@code q}. A completed quest that stands
     * for {@code q} claims its room. Any other completed quest claims it while
     * the room still matches that quest's recipe, unless that recipe is a
     * from-recipe of {@code q}.
     */
    static boolean isClaimedFor(
            Collection<? extends Quest<ResourceLocation, MCRoom>> quests,
            MCRoom room,
            Collection<ResourceLocation> roomRecipes,
            ResourceLocation q
    ) {
        return quests.stream()
                .filter(done -> isCompletedOn(done, room))
                .anyMatch(done -> claimsRoomFor(quests, done, roomRecipes, q));
    }

    private static boolean claimsRoomFor(
            Collection<? extends Quest<ResourceLocation, MCRoom>> quests,
            Quest<ResourceLocation, MCRoom> done,
            Collection<ResourceLocation> roomRecipes,
            ResourceLocation q
    ) {
        if (done.standsFor(q)) {
            return true;
        }
        ResourceLocation recipe = done.getWantedId();
        return roomRecipes.contains(recipe)
                && !isFromRecipeOf(quests, recipe, q);
    }

    private static boolean isCompletedOn(
            Quest<ResourceLocation, MCRoom> quest,
            MCRoom room
    ) {
        MCRoom r = quest.completedOn();
        return r != null
                && r.yCoord == room.yCoord
                && r.doorPos.equals(room.doorPos);
    }

    /**
     * Whether a room for {@code q} may start from a room for {@code recipe}:
     * the empty room is every room's from-recipe, and an open upgrade quest
     * for {@code q} names its own.
     */
    private static boolean isFromRecipeOf(
            Collection<? extends Quest<ResourceLocation, MCRoom>> quests,
            ResourceLocation recipe,
            ResourceLocation q
    ) {
        return SpecialQuests.EMPTY_ROOM.equals(recipe)
                || quests.stream()
                .filter(open -> !open.isComplete())
                .anyMatch(TownQuests.matchesToUpgrade(recipe, q));
    }
}
