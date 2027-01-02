package ca.bradj.questown.commands.test;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.PickableRoots;
import ca.bradj.questown.jobs.ServerJobsRegistry;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity;
import ca.bradj.questown.town.SchoolRooms;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import ca.bradj.questown.town.quests.Quest;
import net.minecraft.world.entity.LivingEntity;

import java.util.AbstractMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * A Block of Progress spent on an open job-change quest, the way a player
 * spends it: on a villager the change-profession tab red-dots, picking the
 * quest's root on the tab that offers it (owner path: JobRootChangeMessage).
 */
final class QuestJobChangeSpend {

    /**
     * @param villager the villager the Block of Progress went to
     * @param taken    the job change was scheduled or started
     */
    record Spend(UUID villager, boolean taken) {
    }

    private final BiConsumer<String, Boolean> check;
    private final Consumer<String> msg;
    private String lastUnpickable = "";

    QuestJobChangeSpend(
            BiConsumer<String, Boolean> check,
            Consumer<String> msg
    ) {
        this.check = check;
        this.msg = msg;
    }

    /**
     * Spends on the first red-dotted villager a tab offers a quest root
     * for. Empty when no Block of Progress was spent: none in the pool, no
     * red-dotted villager, or no tab offers any open quest's root yet.
     */
    Optional<Spend> spend(TownFlagBlockEntity flag) {
        if (flag.getBlocksOfProgress() <= 0) {
            return Optional.empty();
        }
        // A red-dotted villager (TownQuests.wantsJobChangeFrom: still a
        // gatherer) is the one a player picks; whoever is first may already
        // be the hunter.
        for (LivingEntity v : flag.getVillagerHandle().entities()) {
            VisitorMobEntity villager = (VisitorMobEntity) v;
            if (!flag.wantsJobChangeFrom(villager.getJobId())) {
                continue;
            }
            Optional<String> root = offeredQuestRoot(flag, villager);
            if (root.isPresent()) {
                return Optional.of(pickQuestRoot(flag, villager, root.get()));
            }
            logUnpickable(flag, villager);
        }
        return Optional.empty();
    }

    private static Optional<String> offeredQuestRoot(
            TownFlagBlockEntity flag,
            VisitorMobEntity villager
    ) {
        String currentRoot = villager.getJobId().rootId();
        return QuestRootPick.firstOfferedRoot(
                openJobChangeRoots(flag, villager),
                currentRoot,
                flag.hidesJobChangeFrom(villager.getJobId()),
                flag.discoveredAtSchool(currentRoot),
                SchoolRooms.hasSchool(flag)
        );
    }

    /**
     * The roots of the open job-change quests this villager may complete:
     * unowned ones and its own, oldest first.
     */
    private static List<String> openJobChangeRoots(
            TownFlagBlockEntity flag,
            VisitorMobEntity villager
    ) {
        return flag.getQuestHandle().getAllQuestsWithRewards().stream()
                .map(AbstractMap.SimpleEntry::getKey)
                .filter(q -> q.getType() == Quest.QuestType.JOB_CHANGE)
                .filter(q -> !q.isComplete())
                .filter(q -> q.getOwner() == null
                        || q.getOwner().equals(villager.getVUID()))
                .map(q -> JobID.fromRL(q.getWantedId()).rootId())
                .distinct()
                .toList();
    }

    /** The pick a player's click sends for this root. */
    private Spend pickQuestRoot(
            TownFlagBlockEntity flag,
            VisitorMobEntity villager,
            String root
    ) {
        Optional<PickableRoots.Pick> pick = spendBopForRoot(
                flag, villager, root
        );
        if (pick.isEmpty()) {
            return new Spend(villager.getUUID(), false);
        }
        Optional<JobID> taken = flag.requestJobRootChange(
                villager.getUUID(), false, pick.get().job()
        );
        check.accept("bop-job-change-taken", taken.isPresent());
        msg.accept("Spent a BOP on townie "
                + VillageGrowthExecutor.shortId(villager)
                + " for the open job-change quest, picked " + root
                + ": takes " + taken.map(JobID::toString).orElse("nothing"));
        return new Spend(villager.getUUID(), taken.isPresent());
    }

    /**
     * Pays for the root from the flag's pool, as
     * JobRootChangeMessage#spendBopAndRequest does. Empty when the root is
     * not a registered job or the pool was empty.
     */
    private Optional<PickableRoots.Pick> spendBopForRoot(
            TownFlagBlockEntity flag,
            VisitorMobEntity villager,
            String root
    ) {
        Optional<PickableRoots.Pick> pick = PickableRoots.resolve(
                root, ServerJobsRegistry.getAllRootJobs()
        );
        boolean spent = pick.isPresent() && flag.takeOldestBop().isPresent();
        check.accept("bop-spent-for-job-change", spent);
        if (!spent) {
            msg.accept("FAIL no BOP spent on townie "
                    + VillageGrowthExecutor.shortId(villager)
                    + " for " + root + " (registered root: "
                    + pick.isPresent() + ")");
            return Optional.empty();
        }
        return pick;
    }

    /** Once per change in reason, so a wait for a school logs one line. */
    private void logUnpickable(
            TownFlagBlockEntity flag,
            VisitorMobEntity villager
    ) {
        String line = openJobChangeRoots(flag, villager) + " for "
                + villager.getJobId().rootId() + ", school "
                + SchoolRooms.hasSchool(flag);
        if (line.equals(lastUnpickable)) {
            return;
        }
        lastUnpickable = line;
        msg.accept("KNOWN open job-change quests, a BOP in hand, no tab "
                + "offers their root: " + line);
    }
}
