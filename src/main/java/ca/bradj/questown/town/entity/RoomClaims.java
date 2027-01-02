package ca.bradj.questown.town.entity;

import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.special.SpecialQuests;
import ca.bradj.roomrecipes.serialization.MCRoom;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;

/**
 * Each room quest needs its own room: a room that already serves a completed
 * quest cannot complete another one.
 */
final class RoomClaims {

    private RoomClaims() {
    }

    /**
     * Whether {@code room}, matching {@code roomRecipes}, is already used, so
     * it cannot complete a quest for {@code wantedId}. A completed quest that
     * stands for {@code wantedId} claims its room. Any other completed quest
     * claims it while the room still matches that quest's recipe, unless that
     * recipe is a from-recipe of {@code wantedId}.
     */
    static boolean isClaimedFor(
            Collection<? extends Quest<ResourceLocation, MCRoom>> quests,
            MCRoom room,
            Collection<ResourceLocation> roomRecipes,
            ResourceLocation wantedId
    ) {
        return quests.stream()
                .filter(done -> isCompletedOn(done, room))
                .anyMatch(done -> claimsRoomFor(
                        quests, done, roomRecipes, wantedId));
    }

    private static boolean claimsRoomFor(
            Collection<? extends Quest<ResourceLocation, MCRoom>> quests,
            Quest<ResourceLocation, MCRoom> done,
            Collection<ResourceLocation> roomRecipes,
            ResourceLocation wantedId
    ) {
        if (done.standsFor(wantedId)) {
            return true;
        }
        ResourceLocation recipe = done.getWantedId();
        return roomRecipes.contains(recipe)
                && !isFromRecipeOf(quests, recipe, wantedId);
    }

    private static boolean isCompletedOn(
            Quest<ResourceLocation, MCRoom> quest,
            MCRoom room
    ) {
        MCRoom completedOn = quest.completedOn();
        return completedOn != null
                && completedOn.yCoord == room.yCoord
                && completedOn.doorPos.equals(room.doorPos);
    }

    /**
     * Whether a room for {@code wantedId} may start from a room for
     * {@code recipe}: the empty room is every room's from-recipe, and an open
     * upgrade quest for {@code wantedId} names its own.
     */
    private static boolean isFromRecipeOf(
            Collection<? extends Quest<ResourceLocation, MCRoom>> quests,
            ResourceLocation recipe,
            ResourceLocation wantedId
    ) {
        return SpecialQuests.EMPTY_ROOM.equals(recipe)
                || hasOpenUpgrade(quests, recipe, wantedId);
    }

    private static boolean hasOpenUpgrade(
            Collection<? extends Quest<ResourceLocation, MCRoom>> quests,
            ResourceLocation from,
            ResourceLocation to
    ) {
        return quests.stream()
                .filter(open -> !open.isComplete())
                .anyMatch(TownQuests.matchesToUpgrade(from, to));
    }
}
