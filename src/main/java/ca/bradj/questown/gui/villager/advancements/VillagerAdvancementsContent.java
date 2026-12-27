package ca.bradj.questown.gui.villager.advancements;

import ca.bradj.questown.gui.RenderContext;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.jobs.Jobs;
import ca.bradj.questown.mc.Compat;
import com.google.common.collect.Maps;
import com.google.common.util.concurrent.AtomicDouble;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.Predicate;

public class VillagerAdvancementsContent {
    private final Minecraft minecraft;
    private final VillagerAdvancementsScreen screen;
    private final DisplayInfo display;
    private final ItemStack icon;
    private final Component title;
    private final VillagerAdvancementsWidget root;
    private final Map<JobID, VillagerAdvancementsWidget> widgets;
    private final Collection<JobID> unlockedJobs;
    /** Locked skills whose room the town has never had: drawn black, "???" on hover, no click. */
    private final Collection<JobID> unknownJobs;
    private double scrollX;
    private double scrollY;
    private int minX = Integer.MAX_VALUE;
    private int minY = Integer.MAX_VALUE;
    private int maxX = Integer.MIN_VALUE;
    private int maxY = Integer.MIN_VALUE;
    private float fade;
    private boolean initializedToCenter;
    private @Nullable VillagerAdvancementsWidget hoveredWidget;

    public VillagerAdvancementsContent(
            Minecraft minecraft,
            VillagerAdvancementsScreen screen,
            DisplayInfo p_97150_,
            @Nullable JobID currentJob,
            Collection<JobID> unlockedJobs,
            Collection<JobID> unlockableJobs,
            Collection<JobID> stockedLockedJobs,
            Collection<JobID> unknownJobs,
            JobRelationship allJobs
    ) {
        this.unlockedJobs = unlockedJobs;
        this.unknownJobs = unknownJobs;
        this.widgets = Maps.newLinkedHashMap();
        this.minX = Integer.MAX_VALUE;
        this.minY = Integer.MAX_VALUE;
        this.maxX = Integer.MIN_VALUE;
        this.maxY = Integer.MIN_VALUE;
        this.minecraft = minecraft;
        this.screen = screen;
        this.display = p_97150_;
        this.icon = p_97150_.getIcon();
        this.title = p_97150_.getTitle();

        if (!Minecraft.getInstance().player.isCreative()) {
            allJobs = allJobs.filtered(v -> unlockedJobs.contains(v) || unlockableJobs.contains(v));
        }

        Map<JobID, Float> ys = preComputeLayout(allJobs);

        Float minnY = ys.values().stream().min(Float::compare).orElse(0f);

        p_97150_.setLocation(p_97150_.getX(), p_97150_.getY() - minnY);
        this.root = makeRoot(minecraft, p_97150_, currentJob, allJobs);

        allJobs.forEach(
                this.root,
                (JobRelationship adv, JobRelationship.ContextualPosition p, VillagerAdvancementsWidget parentWidget) -> {
                    boolean unknown = unknownJobs.contains(adv.id());
                    DisplayInfo di = new DisplayInfo(
                            VillagerAdvancements.getIcon(adv.id()),
                            unknown ? Compat.translatable("menu.jobs.unknown") : Jobs.getVariantNameComponent(adv.id()),
                            // A locked skill the town already has supplies for says so when hovered.
                            !unknown && stockedLockedJobs.contains(adv.id())
                                    ? Compat.translatable("menu.jobs.supplies_in_storage")
                                    : Compat.literal(""),
                            display.getBackground(),
                            display.getType(),
                            false,
                            false,
                            false
                    );
                    di.setLocation(parentWidget.display.getX() + 1, ys.get(adv.id()) - minnY);
                    VillagerAdvancementsWidget newWidget = new VillagerAdvancementsWidget(
                            this,
                            minecraft,
                            di,
                            adv.id(),
                            currentJob != null && currentJob.equals(adv.id()),
                            unlockedJobs.contains(adv.id()),
                            parentWidget.id,
                            unlockableJobs.contains(adv.id()),
                            unknown
                    );
                    this.addWidget(newWidget, adv.id());
                    return newWidget;
                },
                v -> unlockedJobs.contains(v.id()) || unlockedJobs.contains(v.parentId)
        );
    }

    private @NotNull VillagerAdvancementsWidget makeRoot(
            Minecraft minecraft,
            DisplayInfo p_97150_,
            @org.jetbrains.annotations.Nullable JobID currentJob,
            JobRelationship allJobs
    ) {
        if (!allJobs.equals(VillagerAdvancements.all())) {
            DisplayInfo di = new DisplayInfo(
                    VillagerAdvancements.getIcon(allJobs.id()),
                    Jobs.getVariantNameComponent(allJobs.id()),
                    Compat.literal(""),
                    display.getBackground(),
                    display.getType(),
                    false,
                    false,
                    false
            );
            di.setLocation(p_97150_.getX() + 1, p_97150_.getY());
            VillagerAdvancementsWidget vaw = new VillagerAdvancementsWidget(
                    this,
                    minecraft,
                    di,
                    allJobs.id(),
                    currentJob.equals(allJobs.id()),
                    true,
                    null,
                    true
            );
            this.addWidget(vaw, allJobs.id());
            return vaw;
        }

        JobID unemployed = new JobID("unemployed", "unemployed");
        VillagerAdvancementsWidget vaw = new VillagerAdvancementsWidget(
                this,
                minecraft,
                p_97150_,
                unemployed,
                currentJob == null,
                true,
                null,
                true
        );
        this.addWidget(vaw, unemployed);
        return vaw;
    }

    public boolean isLocked(JobID id) {
        return !unlockedJobs.contains(id);
    }

    private record Precompute(AtomicDouble spaceUsedBySiblings, float parentY) {
    }

    @NotNull
    private Map<JobID, Float> preComputeLayout(JobRelationship advancements) {
        HashMap<JobID, Float> map = new HashMap<>();
        Predicate<JobRelationship> jp = v -> unlockedJobs.contains(v.id()) || unlockedJobs.contains(
                v.parentId);
        advancements.forEach(
                new Precompute(new AtomicDouble(0.0), 0f),
                (JobRelationship adv, JobRelationship.ContextualPosition p, Precompute pre) -> {
                    int totalHeight = p.relevantLeafNodes();
                    float radius = totalHeight / 2f;
                    float ownSize = adv.countLeafNodes(jp);
                    AtomicDouble spaceUsed = pre.spaceUsedBySiblings();
                    float y = pre.parentY() - radius + spaceUsed.floatValue() + (ownSize / 2f);
                    spaceUsed.set(spaceUsed.floatValue() + ownSize);
                    map.put(adv.id(), y);
                    return new Precompute(new AtomicDouble(0.0), y);
                },
                jp
        );
        return map;
    }

    public Component getTitle() {
        return this.title;
    }

    public DisplayInfo getDisplay() {
        return this.display;
    }

    public void drawContents(RenderContext ctx) {
        if (!this.initializedToCenter) {
            this.scrollX = (double) (117 - (this.maxX + this.minX) / 2);
            this.scrollY = (double) (VillagerAdvancementsScreen.PANE_HEIGHT / 2 - (this.maxY + this.minY) / 2);
            this.initializedToCenter = true;
        }
        ctx.pose().pushPose();
        ctx.fill(234, VillagerAdvancementsScreen.PANE_HEIGHT, 0, 0, -16777216);
        net.minecraft.resources.ResourceLocation resourcelocation = this.display.getBackground().orElse(null);
        if (resourcelocation != null) {
            int i = Mth.floor(this.scrollX);
            int j = Mth.floor(this.scrollY);
            int k = i % 16;
            int l = j % 16;

            for (int i1 = -1; i1 <= 15; ++i1) {
                for (int j1 = -1; j1 <= VillagerAdvancementsScreen.PANE_HEIGHT / 16 + 1; ++j1) {
                    ctx.blit(resourcelocation, k + 16 * i1, l + 16 * j1, 0.0F, 0.0F, 16, 16, 16, 16);
                }
            }
        }

        int i2 = Mth.floor(this.scrollX);
        int j2 = Mth.floor(this.scrollY);
        this.root.drawConnectivity(ctx, i2, j2, true);
        this.root.drawConnectivity(ctx, i2, j2, false);
        this.root.draw(ctx, i2, j2);
        drawMoreArrows(ctx, j2);
        ctx.pose().popPose();
    }

    /**
     * A tree taller than the pane gets a small arrow at each edge that cuts nodes off, so the
     * player knows to scroll. The pane never scrolls by itself.
     */
    private void drawMoreArrows(RenderContext ctx, int scrollY) {
        int left = 234 - 11;
        if (scrollY + this.minY < 0) {
            drawArrow(ctx, left, 3, true);
        }
        if (scrollY + this.maxY > VillagerAdvancementsScreen.PANE_HEIGHT) {
            drawArrow(ctx, left, VillagerAdvancementsScreen.PANE_HEIGHT - 8, false);
        }
    }

    // A 7px wide, 4px tall white triangle with a black drop shadow.
    private static void drawArrow(RenderContext ctx, int left, int top, boolean up) {
        for (int pass = 0; pass < 2; pass++) {
            int offset = pass == 0 ? 1 : 0;
            int color = pass == 0 ? 0xFF000000 : 0xFFFFFFFF;
            for (int row = 0; row < 4; row++) {
                int half = up ? row : 3 - row;
                int y = top + row + offset;
                ctx.fill(left + 3 - half + offset, y, left + 4 + half + offset, y + 1, color);
            }
        }
    }

    public void drawTooltips(
            RenderContext ctx,
            int p_97185_,
            int p_97186_,
            int p_97187_,
            int p_97188_
    ) {
        ctx.pose().pushPose();
        ctx.pose().translate(0.0, 0.0, -200.0);
        ctx.fill(0, 0, 234, VillagerAdvancementsScreen.PANE_HEIGHT, Mth.floor(this.fade * 255.0F) << 24);
        boolean flag = false;
        int i = Mth.floor(this.scrollX);
        int j = Mth.floor(this.scrollY);
        if (p_97185_ > 0 && p_97185_ < 234 && p_97186_ > 0 && p_97186_ < VillagerAdvancementsScreen.PANE_HEIGHT) {
            Iterator var9 = this.widgets.values().iterator();

            boolean found = false;
            while (var9.hasNext()) {
                VillagerAdvancementsWidget advancementwidget = (VillagerAdvancementsWidget) var9.next();
                if (!advancementwidget.isMouseOver(i, j, p_97185_, p_97186_)) {
                    continue;
                }
                if (!(minecraft.player.isCreative() || unlockedJobs.contains(advancementwidget.id) || unlockedJobs.contains(
                        advancementwidget.parentId))) {
                    continue;
                }
                flag = true;
                advancementwidget.drawHover(ctx, i, j, this.fade, p_97187_, p_97188_);
                this.hoveredWidget = advancementwidget;
                found = true;
                break;
            }
            if (!found) {
                this.hoveredWidget = null;
            }

        }

        ctx.pose().popPose();
        if (flag) {
            this.fade = Mth.clamp(this.fade + 0.02F, 0.0F, 0.3F);
        } else {
            this.fade = Mth.clamp(this.fade - 0.04F, 0.0F, 1.0F);
        }

    }

    public void scroll(
            double p_97152_,
            double p_97153_
    ) {
        if (this.maxX - this.minX > 234) {
            this.scrollX = Mth.clamp(this.scrollX + p_97152_, (double) (-(this.maxX - 234)), 0.0);
        }

        if (this.maxY - this.minY > VillagerAdvancementsScreen.PANE_HEIGHT) {
            this.scrollY = Mth.clamp(this.scrollY + p_97153_, (double) (-(this.maxY - VillagerAdvancementsScreen.PANE_HEIGHT)), 0.0);
        }
    }

    private void addWidget(
            VillagerAdvancementsWidget p_97176_,
            JobID advancement
    ) {
        this.widgets.put(advancement, p_97176_);
        int i = p_97176_.getX();
        int j = i + 28;
        int k = p_97176_.getY();
        int l = k + 27;
        this.minX = Math.min(this.minX, i);
        this.maxX = Math.max(this.maxX, j);
        this.minY = Math.min(this.minY, k);
        this.maxY = Math.max(this.maxY, l);
        Iterator var7 = this.widgets.values().iterator();

        while (var7.hasNext()) {
            VillagerAdvancementsWidget advancementwidget = (VillagerAdvancementsWidget) var7.next();
            advancementwidget.attachToParent();
        }

    }

    @Nullable
    public VillagerAdvancementsWidget getWidget(JobID p_97181_) {
        return (VillagerAdvancementsWidget) this.widgets.get(p_97181_);
    }

    public VillagerAdvancementsScreen getScreen() {
        return this.screen;
    }

    public @Nullable JobID getClickJob(
            double mouseX,
            double mouseY
    ) {
        if (this.hoveredWidget == null || unknownJobs.contains(this.hoveredWidget.id)) {
            return null;
        }
        return this.hoveredWidget.id;
    }
}
