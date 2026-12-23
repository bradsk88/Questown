package ca.bradj.questown.gui;

import ca.bradj.questown.jobs.IStatus;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.declarative.DinerNoTableWork;
import ca.bradj.questown.jobs.declarative.DinerWork;
import ca.bradj.questown.jobs.declarative.meta.DinerRawFoodWork;
import ca.bradj.questown.jobs.declarative.nomc.WorkSeekerJob;
import ca.bradj.questown.jobs.production.ProductionStatus;
import ca.bradj.questown.mc.Compat;
import com.google.common.collect.ImmutableList;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class JobTooltips {
    /** Shown when a job's status has no tooltip of its own. */
    static final String FALLBACK_LINE_1 = "%s is busy with their work.";
    static final String FALLBACK_LINE_2 = "";

    public static ImmutableList<Component> get(
            ProductionStatus status,
            JobID jobId
    ) {
        @Nullable ImmutableList<Component> overrides = ClientAccess.getStatusText(jobId, status);
        if (overrides == null) {
            return buildStandardTooltipKeys(status, jobId);
        }
        net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
        return level != null && isNight(level.getDayTime()) ? restingAtNight(overrides) : overrides;
    }

    static final String DOWNTIME_KEY = "questown.tooltips.villagers.job_common.status_1.DOWNTIME";

    /** The vanilla bed window (clear weather): the hours a player can sleep. */
    static boolean isNight(long dayTime) {
        long t = dayTime % 24000L;
        return t >= 12542 && t < 23460;
    }

    /** Downtime reads as relaxing by day and resting at night; the villager does the same either way. */
    static ImmutableList<Component> restingAtNight(ImmutableList<Component> lines) {
        return lines.stream()
                .map(c -> c.getContents() instanceof TranslatableContents t && DOWNTIME_KEY.equals(t.getKey())
                        ? (Component) Compat.translatable(DOWNTIME_KEY + "_NIGHT", t.getArgs())
                        : c)
                .collect(ImmutableList.toImmutableList());
    }

    public static @NotNull ImmutableList<Component> buildStandardTooltipKeys(
            IStatus<?> status,
            JobID jobId
    ) {
        // TODO: Render root AND current job
        ImmutableList<Component> components;
        @Nullable String cat = status.getCategoryId();
        if (cat == null) {
            cat = jobId.jobId();
        }

        // TODO: Handle work seeker statuses some where else
        if (WorkSeekerJob.isSeekingWork(jobId)) {
            cat = "work_seeker";
        }
        if (
                DinerNoTableWork.isDining(jobId) ||
                        DinerWork.isDining(jobId) ||
                        DinerRawFoodWork.isDining(jobId)
        ) {
            cat = "diner";
        }
        Component jobName = Compat.translatable("jobs." + jobId.rootId());
        String key1 = String.format("tooltips.villagers.job.%s.status_1.%s", cat, status.nameV2());
        String key2 = String.format("tooltips.villagers.job.%s.status_2.%s", cat, status.nameV2());
        components = ImmutableList.of(
                Compat.translatableWithFallback(key1, FALLBACK_LINE_1, jobName),
                Compat.translatableWithFallback(key2, FALLBACK_LINE_2, jobName)
        );
        return components;
    }

}
