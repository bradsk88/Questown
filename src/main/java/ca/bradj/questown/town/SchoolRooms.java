package ca.bradj.questown.town;

import ca.bradj.questown.Questown;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import ca.bradj.questown.town.entity.TownFlags;
import ca.bradj.questown.town.rooms.RoomDoors;
import ca.bradj.roomrecipes.adapter.RoomRecipeMatch;
import ca.bradj.roomrecipes.serialization.MCRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The town's schools: rooms with a lectern and a seating marker, where new professions are learned. */
public final class SchoolRooms {

    private SchoolRooms() {
    }

    public static final ResourceLocation SCHOOL = Questown.ResourceLocation("school");

    public static boolean hasSchool(TownFlagBlockEntity town) {
        return !schoolRooms(town).isEmpty();
    }

    /** The town with a school room holding {@code pos}, or null. */
    public static @Nullable TownFlagBlockEntity townWithSchoolAt(
            Level level,
            BlockPos pos
    ) {
        for (TownFlagBlockEntity town : TownFlags.all()) {
            if (town.getLevel() == level
                    && RoomDoors.roomHolding(schoolRooms(town), pos).isPresent()) {
                return town;
            }
        }
        return null;
    }

    private static List<MCRoom> schoolRooms(TownFlagBlockEntity town) {
        return town.getRoomHandle()
                   .getRoomsMatching(SCHOOL)
                   .stream()
                   .map(RoomRecipeMatch::getRoom)
                   .toList();
    }
}
