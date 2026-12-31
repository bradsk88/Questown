package ca.bradj.questown.gui;

import ca.bradj.questown.commands.JobArgument;
import ca.bradj.questown.core.Pair;
import ca.bradj.questown.core.UtilClean;
import ca.bradj.questown.gui.villager.advancements.VillagerAdvancementsScreen;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.production.ProductionStatus;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

public class ClientAccess {

    private static final Map<Pair<JobID, ProductionStatus>, ResourceLocation> artOverrides = new HashMap<>();
    private static final Map<Pair<JobID, ProductionStatus>, ImmutableList<Component>> textOverrides = new HashMap<>();

    public static boolean openVillagerAdvancements(
            BlockPos flagPos,
            UUID villagerUUID,
            Collection<JobID> unlockedJobs,
            Collection<JobID> unlockableJobs,
            Collection<JobID> stockedLockedJobs,
            Collection<JobID> unknownJobs,
            JobID currentJob,
            boolean showBlockOfProgressTab,
            boolean showInventoryTab
    ) {
        return openScreen(() -> new VillagerAdvancementsScreen(
                flagPos,
                villagerUUID,
                unlockedJobs,
                unlockableJobs,
                stockedLockedJobs,
                unknownJobs,
                currentJob,
                showBlockOfProgressTab,
                showInventoryTab
        ));
    }

    public static void openWorkRequestConfirm(
            Ingredient itemRequested,
            Map<JobID, ResourceLocation> iconsForJobsWhichProduceResult,
            BlockPos flagPos
    ) {
        openScreen(() -> new WorkRequestConfirmScreen(itemRequested, iconsForJobsWhichProduceResult, flagPos));
    }

    public static void openRelocationConfirm(
            BlockPos targetPos,
            int farFixtureCount
    ) {
        openScreen(() -> new RelocationConfirmScreen(targetPos, farFixtureCount));
    }

    public static void openPathsComingSoon() {
        openScreen(PathsComingSoonScreen::new);
    }

    public static void openDormantFlag(BlockPos flagPos) {
        openScreen(() -> new DormantFlagScreen(flagPos));
    }

    public static void openItemJobs(
            Ingredient requestedItem,
            Collection<UIJob> jobs,
            BlockPos flagPos,
            int flagBops
    ) {
        openScreen(() -> new ItemJobsScreen(
                requestedItem, jobs, flagPos, flagBops
        ));
    }

    public static void openSkillDetails(UIJob job, BlockPos flagPos, java.util.UUID villager, boolean locked, int flagBops) {
        openScreen(() -> ItemJobsScreen.forSkill(job, flagPos, villager, locked, flagBops));
    }

    public static void syncJobsForCommands(
            ImmutableList<JobID> jobs
    ) {
        JobArgument.jobIDs = jobs;
    }

    public static boolean openScreen(Supplier<Screen> screen) {
        Minecraft.getInstance().setScreen(screen.get());
        return true;
    }

    public static void showHint(Component c) {
        Minecraft.getInstance().gui.setOverlayMessage(c, false);
    }

    // Shown until the player sleeps.
    @Nullable
    private static net.minecraft.client.gui.components.toasts.TutorialToast activeTutorialToast;
    private static boolean activeToastIsCampReady;

    public static void showTutorialToast(Component title, Component description) {
        Minecraft mc = Minecraft.getInstance();
        dismissTutorialToast();
        activeToastIsCampReady = title.getContents() instanceof TranslatableContents tc
                && CampReadyToast.TITLE_KEY.equals(tc.getKey());
        net.minecraft.client.gui.components.toasts.TutorialToast toast =
                new net.minecraft.client.gui.components.toasts.TutorialToast(
                        net.minecraft.client.gui.components.toasts.TutorialToast.Icons.RIGHT_CLICK,
                        title, description, false
                );
        activeTutorialToast = toast;
        mc.getToasts().addToast(toast);
    }

    public static void showPathStartedToast(Component name, net.minecraft.world.item.ItemStack icon) {
        Minecraft.getInstance().getToasts().addToast(new ca.bradj.questown.mc.PathStartedToast(name, icon));
    }

    /** Hides the camp-ready toast once the player is asleep. */
    public static void tickTutorialToasts() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.isSleeping()) {
            dismissTutorialToast();
            return;
        }
        if (mc.level != null && CampReadyToast.hideNow(activeToastIsCampReady, mc.level.getDayTime())) {
            dismissTutorialToast();
        }
    }

    public static void dismissTutorialToast() {
        if (activeTutorialToast != null) {
            activeTutorialToast.hide();
            activeTutorialToast = null;
        }
        activeToastIsCampReady = false;
    }

    public static void syncBopDeposits(
            FlagTabsEmbedding.FlagInfo flagInfo,
            ImmutableList<String> bopRootJobs
    ) {
        Screen open = Minecraft.getInstance().screen;
        if (open instanceof TownBlockofProgressScreen bopScreen) {
            bopScreen.syncDeposits(flagInfo, bopRootJobs);
        }
    }

    public static void closeScreens() {
        Minecraft.getInstance().setScreen(null);
    }

    public static void storeArtOverride(
            JobID id,
            ProductionStatus status,
            ResourceLocation artID
    ) {
        artOverrides.put(new Pair<>(id, status), artID);
    }

    public static ResourceLocation getArt(JobID id, ProductionStatus status) {
        return UtilClean.getOrDefault(artOverrides, new Pair<>(id, status), StatusArt.ERROR_TEX);
    }

    public static void storeTextOverride(
            ProductionStatus status,
            StatusPacket packet
    ) {
        textOverrides.put(new Pair<>(packet.jobId(), status), packet.texts());
    }

    public static @Nullable ImmutableList<Component> getStatusText(
            JobID jobId,
            ProductionStatus status
    ) {
        return UtilClean.getOrDefault(textOverrides, new Pair<>(jobId, status), null);
    }
}
