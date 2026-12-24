package ca.bradj.questown.gui.villager.advancements;

import ca.bradj.questown.jobs.JobID;
import com.google.common.collect.ImmutableList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import ca.bradj.questown.loader.Loader;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public class VillagerAdvancements {

    private static final Map<JobID, ResourceLocation> icons = new HashMap<>();
    // This gets populated via register
    private static final JobRelationship all = new JobRelationship(
            null, null,
            ImmutableList.of()
    );
    private static List<Supplier<JobID>> unregistered = new ArrayList<>();

    public static JobRelationship all() {
        return all;
    }

    /** Each root's own job (the one with no parent), by root id. */
    private static final Map<String, JobID> rootJobs = new HashMap<>();

    /** The icon of a root's own job, or empty while the client hasn't heard of it. */
    public static ItemStack rootIcon(String root) {
        JobID j = rootJobs.get(root);
        return j == null || icons.get(j) == null ? ItemStack.EMPTY : getIcon(j);
    }

    public static void registerOnClientSide(JobID id, JobID parentID) {
        if (parentID == null) {
            rootJobs.put(id.rootId(), id);
        }
        // TODO[Performance]: audit performance
        Supplier<JobID> lambda = () -> addToParentOrReturn(id, parentID, all);
        JobID notRegistered = lambda.get();
        if (notRegistered != null) {
            unregistered.add(lambda);
            return;
        }
        if (unregistered.isEmpty()) {
            return;
        }
        ImmutableList.Builder<Supplier<JobID>> b = ImmutableList.builder();
        for (Supplier<JobID> jobIDSupplier : unregistered) {
            JobID stillUnregged = jobIDSupplier.get();
            if (stillUnregged != null) {
                b.add(jobIDSupplier);
            }
        }
        unregistered.clear();
        unregistered.addAll(b.build());
    }

    private static JobID addToParentOrReturn(JobID id, JobID parentID, JobRelationship rels) {
        if (rels.id() == null && parentID == null) {
            rels.addChildLeaf(id);
            return null;
        }
        if (rels.id() != null && rels.id().equals(parentID)) {
            rels.addChildLeaf(id);
            return null;
        }
        for (JobRelationship rel : rels) {
            JobID v = addToParentOrReturn(id, parentID, rel);
            if (v == null) {
                return null;
            }
        }
        return id;
    }

    public static void registerIcons(Map<JobID, ResourceLocation> in) {
        icons.clear();;
        icons.putAll(in);
    }

    /** The icon's item id, or null until the server has sent it. */
    public static @Nullable ResourceLocation getIconId(JobID job) {
        return icons.get(job);
    }

    public static ItemStack getIcon(JobID prerequisite) {
        // TODO: Handle item not found
        return Loader.itemFromId(icons.get(prerequisite)).getDefaultInstance();
    }
}
