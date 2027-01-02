package ca.bradj.questown.town;

import ca.bradj.questown.core.VillagerUUID;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.ServerJobsRegistry;
import ca.bradj.questown.jobs.Works;
import ca.bradj.questown.jobs.gatherer.Loots;
import ca.bradj.questown.loader.Loader;
import ca.bradj.questown.mobs.visitor.VisitorMobEntity;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import ca.bradj.questown.town.interfaces.VillagerHolder;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

/** The skills a town's villagers have, and what those skills produce. */
public final class TownSkills {

    private TownSkills() {
    }

    /**
     * Each villager's current job plus their
     * {@link VillagerHolder#getUnlockableSkills}, locked or not.
     */
    public static ImmutableSet<JobID> ofVillagers(
            TownFlagBlockEntity unsafeTown,
            Collection<? extends LivingEntity> entities
    ) {
        VillagerHolder villagers = unsafeTown.getVillagerHandle();
        ImmutableSet.Builder<JobID> skills = ImmutableSet.builder();
        for (LivingEntity entity : entities) {
            if (entity instanceof VisitorMobEntity vme) {
                skills.add(vme.getJobId());
                skills.addAll(villagers.getUnlockableSkills(vme.getUUID()));
            }
        }
        return skills.build();
    }

    /**
     * The jobs the villagers can work now: see {@link #workableSkills}.
     */
    static ImmutableSet<JobID> unlockedOfVillagers(
            VillagerHolder villagers,
            Collection<? extends VisitorMobEntity> villagerEntities
    ) {
        ImmutableMap<VillagerUUID, ImmutableSet<JobID>> unlocked =
                villagers.getUnlockedJobs();
        ImmutableSet.Builder<JobID> skills = ImmutableSet.builder();
        for (VisitorMobEntity villager : villagerEntities) {
            skills.addAll(workableSkills(
                    villager.getJobId(),
                    unlocked.getOrDefault(
                            VillagerUUID.from(villager.getUUID()),
                            ImmutableSet.of()
                    )
            ));
        }
        return skills.build();
    }

    /**
     * A villager's current job and the skills they have unlocked on its tree.
     * Skills left behind on a tree from before a job change are left out.
     */
    static ImmutableSet<JobID> workableSkills(
            JobID currentJob,
            Collection<JobID> unlocked
    ) {
        ImmutableSet.Builder<JobID> skills = ImmutableSet.builder();
        skills.add(currentJob);
        unlocked.stream().filter(currentJob::sameRoot).forEach(skills::add);
        return skills.build();
    }

    /** The job's results the town knows of, e.g. loot already brought back. */
    public static ImmutableList<ItemStack> knownResults(
            TownFlagBlockEntity unsafeTown,
            JobID job
    ) {
        return ServerJobsRegistry
                .getResults(unsafeTown.getTownDataForDisplay(), job)
                .stream()
                .map(v -> v.get().getDefaultInstance())
                .collect(ImmutableList.toImmutableList());
    }

    /**
     * What a skill's details list under "Produces": a trip job's default
     * table, most likely first; any other job, its known results.
     */
    public static ImmutableList<ItemStack> detailsResults(
            TownFlagBlockEntity unsafeTown,
            JobID job
    ) {
        @Nullable String table = defaultLootTable(job);
        if (table == null) {
            return knownResults(unsafeTown, job);
        }
        ResourceManager rm = unsafeTown.getServerLevel()
                                       .getServer()
                                       .getResourceManager();
        ImmutableList.Builder<ItemStack> b = ImmutableList.builder();
        for (String id : Loots.getMostLikelyItems(rm, table)) {
            @Nullable Item item = Loader.itemFromId(new ResourceLocation(id));
            if (item != null) {
                b.add(item.getDefaultInstance());
            }
        }
        return b.build();
    }

    public static boolean detailsList(
            TownFlagBlockEntity unsafeTown,
            JobID job,
            Ingredient item
    ) {
        return detailsResults(unsafeTown, job).stream().anyMatch(item);
    }

    private static @Nullable String defaultLootTable(JobID job) {
        if (!Works.isInitialized() || !Works.ids().contains(job)) {
            return null;
        }
        return Works.get(job).get().lootTableDefault();
    }
}
