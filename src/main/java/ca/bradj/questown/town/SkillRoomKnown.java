package ca.bradj.questown.town;

import ca.bradj.questown.QT;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.ServerJobsRegistry;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import ca.bradj.questown.town.quests.Quest;
import com.google.common.collect.ImmutableSet;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.function.Function;
import java.util.function.Predicate;

/** Which of a villager's locked skills need a room the town has never had; the skills tab shows those as "???". */
public final class SkillRoomKnown {

    private SkillRoomKnown() {
    }

    public static ImmutableSet<JobID> unknown(
            Collection<JobID> unlockable,
            Predicate<JobID> unlocked,
            Function<JobID, @Nullable ResourceLocation> roomFor,
            Predicate<ResourceLocation> townHasHad
    ) {
        return unlockable.stream()
                .filter(j -> !unlocked.test(j))
                .filter(j -> {
                    ResourceLocation room = roomFor.apply(j);
                    return room != null && !townHasHad.test(room);
                })
                .collect(ImmutableSet.toImmutableSet());
    }

    public static @Nullable ResourceLocation roomFor(JobID job) {
        try {
            return ServerJobsRegistry.getRoomForJobId(job);
        } catch (RuntimeException e) {
            QT.GUI_LOGGER.debug("No room known for job {}: {}", job, e.getMessage());
            return null;
        }
    }

    /** The town has the room now, or has completed a quest for it (a room since torn down or upgraded). */
    public static boolean townHasHad(TownFlagBlockEntity flag, ResourceLocation room) {
        if (!flag.getRoomHandle().getRoomsMatching(room).isEmpty()) {
            return true;
        }
        return flag.getQuestHandle().getAllQuestsWithRewards().stream()
                .map(e -> e.getKey())
                .anyMatch(q -> q.getType() == Quest.QuestType.ROOM && q.isComplete() && room.equals(q.getWantedId()));
    }
}
