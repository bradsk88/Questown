package ca.bradj.questown.town;

import ca.bradj.questown.Questown;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import ca.bradj.questown.town.entity.TownFlags;
import ca.bradj.roomrecipes.adapter.RoomRecipeMatch;
import ca.bradj.roomrecipes.core.space.Position;
import ca.bradj.roomrecipes.logic.InclusiveSpaces;
import ca.bradj.roomrecipes.serialization.MCRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

/** The town's schools: rooms with a lectern and a seating marker, where new professions are learned. */
public final class SchoolRooms {

    private SchoolRooms() {
    }

    public static final ResourceLocation SCHOOL = Questown.ResourceLocation("school");

    /** A room's walls are this tall above its floor. */
    private static final int ROOM_HEIGHT = 3;

    public static Collection<RoomRecipeMatch<MCRoom>> schools(TownFlagBlockEntity town) {
        return town.getRoomHandle().getMatches(m -> m.getRecipeIDs().contains(SCHOOL));
    }

    public static boolean hasSchool(TownFlagBlockEntity town) {
        return !schools(town).isEmpty();
    }

    /** The town with a school room holding {@code pos}, or null. */
    public static @Nullable TownFlagBlockEntity townWithSchoolAt(
            Level level,
            BlockPos pos
    ) {
        Position flat = new Position(pos.getX(), pos.getZ());
        for (TownFlagBlockEntity town : TownFlags.all()) {
            if (town.getLevel() != level) {
                continue;
            }
            for (RoomRecipeMatch<MCRoom> m : schools(town)) {
                MCRoom room = m.getRoom();
                if (pos.getY() >= room.yCoord && pos.getY() <= room.yCoord + ROOM_HEIGHT
                        && InclusiveSpaces.contains(room.getSpaces(), flat)) {
                    return town;
                }
            }
        }
        return null;
    }
}
