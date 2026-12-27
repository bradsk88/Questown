package ca.bradj.questown.gui;

import ca.bradj.questown.QT;
import ca.bradj.questown.core.init.items.ItemsInit;
import ca.bradj.questown.core.Coordinate;
import ca.bradj.questown.core.UtilClean;
import ca.bradj.questown.core.network.AddWorkFromUIMessage;
import ca.bradj.questown.core.network.QuestownNetwork;
import ca.bradj.questown.core.network.SpendFlagBopOnSkillMessage;
import ca.bradj.questown.core.network.UnlockJobMessage;
import ca.bradj.questown.jobs.Jobs;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mc.Util;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.apache.commons.lang3.function.TriFunction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

import static ca.bradj.questown.core.network.AddWorkFromUIMessage.Action.CONFIRMED;
import static ca.bradj.questown.core.network.AddWorkFromUIMessage.Action.REJECTED;
import static ca.bradj.questown.gui.PagedCardScreen.*;

public class ItemJobsScreen extends CompatScreen {

    private static final int PRODUCES_SHOWN = 3;


    public static final int EXTRA_HEIGHT = 56;
    // A skill shows one card: no page selector, so the card and the panel lose its rows.
    private static final int PAGER_ROWS_HEIGHT = 2 * BIG_PADDING;
    private final List<UIJob> jobs;
    private final PagedCardScreen<UIJob> delegate;
    private @NotNull Ingredient requestedItem;
    private final BlockPos flagPos;
    private Button addButton;
    // Job lists: teaches the card's job to a villager who can learn it (a dimmed face).
    private @Nullable Button unlockButton;
    // The dimmed face the player clicked; null means the card's first one.
    private @Nullable UUID pickedLearner;
    private final List<FaceBox> faceBoxes = new ArrayList<>();
    // Skill-tree mode: one skill's card, with Unlock or Switch instead of Add.
    private final @Nullable UUID skillVillager;
    private final boolean skillLocked;
    private final int flagBops;
    // This frame's "…" after each card's Produces strip: a click opens that job's full list.
    private final List<ProducesMore> producesMore = new ArrayList<>();

    private record ProducesMore(GuiRect box, Component jobName, List<Ingredient> produces) {
    }

    private record FaceBox(GuiRect box, UIJob.Face face) {
    }

    public ItemJobsScreen(
            Ingredient requestedItem,
            Collection<UIJob> jobs,
            BlockPos flagPos,
            int flagBops
    ) {
        this(requestedItem, jobs, flagPos, null, false, flagBops);
    }

    public static ItemJobsScreen forSkill(UIJob job, BlockPos flagPos, UUID villager, boolean locked, int flagBops) {
        return new ItemJobsScreen(Ingredient.EMPTY, List.of(job), flagPos, villager, locked, flagBops);
    }

    private ItemJobsScreen(
            Ingredient requestedItem,
            Collection<UIJob> jobs,
            BlockPos flagPos,
            @Nullable UUID skillVillager,
            boolean skillLocked,
            int flagBops
    ) {
        super(Compat.translatable(skillVillager == null ? "menu.work_add_confirm.title" : "menu.skill_details.title"));
        this.skillVillager = skillVillager;
        this.skillLocked = skillLocked;
        this.flagBops = flagBops;

        this.delegate = new PagedCardScreen<>(
                () -> height,
                () -> width,
                () -> ImmutableList.copyOf(jobs),
                UtilClean::noOpConsumer,
                this::renderCardContent,
                3,
                16,
                skillVillager == null ? EXTRA_HEIGHT : EXTRA_HEIGHT - PAGER_ROWS_HEIGHT,
                skillVillager == null
        );
        this.jobs = ImmutableList.copyOf(jobs);
        this.requestedItem = requestedItem;
        this.flagPos = flagPos;

    }

    private static final int FLAG_BOP_ICON_SPACE = 20;

    private int flagBopIconX() {
        return addButton.x - FLAG_BOP_ICON_SPACE + 1;
    }

    private int flagBopIconY() {
        return addButton.y + 1;
    }

    private boolean isOverFlagBop(int mouseX, int mouseY) {
        return showsFlagBop() && UtilClean.isCoordInBox(mouseX, mouseY, flagBopIconX(), flagBopIconY(), 16, 16);
    }

    private boolean showsFlagBop() {
        return skillVillager != null && skillLocked && flagBops > 0;
    }

    private void act() {
        if (skillVillager == null) {
            send();
            return;
        }
        UIJob job = jobs.get(0);
        if (skillLocked && flagBops > 0) {
            QuestownNetwork.sendToServer(new SpendFlagBopOnSkillMessage(flagPos, skillVillager, job.jobId()));
            this.onClose();
            return;
        }
        if (skillLocked) {
            QuestownNetwork.sendToServer(new UnlockJobMessage(flagPos, skillVillager, job.jobId(), true));
            this.onClose();
            return;
        }
        SwitchJobConfirmScreen.open(flagPos, skillVillager, job.jobId());
    }

    private @Nullable UIJob currentJob() {
        if (jobs.isEmpty()) {
            return null;
        }
        return jobs.get(delegate.getCurrentPageIndex());
    }

    private @Nullable UIJob.Face learner() {
        UIJob job = currentJob();
        return job == null ? null : job.learner(pickedLearner);
    }

    /** Like the skill tree's Unlock: a Block of Progress from the flag if it has one, else one from the player. */
    private void unlock() {
        UIJob job = currentJob();
        UIJob.Face face = learner();
        if (job == null || face == null) {
            return;
        }
        if (flagBops > 0) {
            QuestownNetwork.sendToServer(new SpendFlagBopOnSkillMessage(flagPos, face.villager(), job.jobId()));
        } else {
            QuestownNetwork.sendToServer(new UnlockJobMessage(flagPos, face.villager(), job.jobId(), true));
        }
        this.onClose();
    }

    private void send() {
        ItemStack first = getFirst();
        if (first.isEmpty()) {
            QT.GUI_LOGGER.error("Cannot add work request for job with empty result");
            return;
        }
        AddWorkFromUIMessage m = new AddWorkFromUIMessage(Ingredient.of(first), flagPos, CONFIRMED);
        QuestownNetwork.sendToServer(m);
    }

    private ItemStack getFirst() {
        // No known producer yet: a loot job's drops show only once the town has seen them.
        if (jobs.isEmpty()) {
            return ItemStack.EMPTY;
        }
        UIJob j = jobs.get(delegate.getCurrentPageIndex());
        // For the item the player clicked, not the job's first product.
        List<ItemStack> r = ProducedMatches.of(j.result(), requestedItem);
        if (r.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack first = r.get(0);
        if (first.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return first;
    }

    @Override
    public boolean keyReleased(
            int keyCode,
            int scanCode,
            int modifiers
    ) {
        if (keyCode == GLFW.GLFW_KEY_Q) { // TODO: Get from user's config
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void init() {
        super.init();
        this.delegate.afterInit(this::addRenderableWidget);
        int pageTopY = ((this.height - delegate.backgroundHeight)) / 2;
        int pageLeftX = ((this.width - backgroundWidth) / 2);
        int buttonHeight = (2 * font.lineHeight) + 2;
        int bopSpace = showsFlagBop() ? FLAG_BOP_ICON_SPACE : 0;
        this.addButton = this.addRenderableWidget(
                Compat.button(
                        Compat.translatable(skillVillager == null ? "menu.item_jobs.add_to_work_requests"
                                : !skillLocked ? "menu.skill_details.switch"
                                : flagBops > 0 ? "menu.skill_details.unlock_from_flag" : "menu.skill_details.unlock"),
                        (p_96776_) -> this.act(),
                        pageLeftX + BIG_PADDING + bopSpace,
                        pageTopY + delegate.backgroundHeight - buttonHeight - BIG_PADDING,
                        backgroundWidth - (2 * BIG_PADDING) - bopSpace,
                        buttonHeight
                )
        );
        if (skillVillager == null) {
            // At the right end of the face strip, beside the faces it teaches.
            int stripHeight = Util.faceWidth * 3;
            int stripY = pageTopY + delegate.backgroundHeight - stripHeight - PagedCardScreen.buttonHeight - 4 - (BIG_PADDING * 2);
            Component label = Compat.translatable("menu.skill_details.unlock");
            int w = font.width(label) + 12;
            this.unlockButton = this.addRenderableWidget(Compat.button(
                    label,
                    b -> this.unlock(),
                    pageLeftX + backgroundWidth - BIG_PADDING - w,
                    stripY + 2,
                    w,
                    stripHeight - 6
            ));
        }
    }

    @Override
    protected void renderPrologue(
            RenderContext ctx,
            int mouseX,
            int mouseY,
            float partialTicks
    ) {
        this.addButton.visible = skillVillager != null || !getFirst().isEmpty();
        if (this.unlockButton != null) {
            this.unlockButton.visible = learner() != null;
        }
        this.producesMore.clear();
        this.faceBoxes.clear();
    }

    @Override
    protected void renderScreenSurface(
            RenderContext ctx,
            int mouseX,
            int mouseY,
            float partialTicks
    ) {
        this.delegate.renderBg(ctx, partialTicks, mouseX, mouseY);
    }

    @Override
    protected void renderScreenContent(
            RenderContext ctx,
            int mouseX,
            int mouseY,
            float partialTicks
    ) {
        if (showsFlagBop()) {
            ItemStack bop = ca.bradj.questown.mc.Compat.copyWithCount(ItemsInit.BLOCK_OF_PROGRESS.get().getDefaultInstance(), Math.min(flagBops, 64));
            ctx.renderItemAndDecorations(bop, flagBopIconX(), flagBopIconY());
        }
        // "Jobs:" introduces the requested item; a skill's card names its job itself.
        GuiRect textArea = getTitleArea();
        if (skillVillager == null) {
            ctx.lightText("Jobs:", textArea.getX(), textArea.getY());
            Ingredients.render(
                    ctx,
                    requestedItem,
                    textArea.getX() + textArea.getWidth() - 16,
                    textArea.getY() - 6
            );
        }
        List<Component> cardTooltip = this.delegate.afterRender(ctx, mouseX, mouseY, partialTicks, jobs, false);
        if (jobs.isEmpty()) {
            // Under the page buttons, so it never covers "Page 1 / 1".
            GuiRect nav = GuiRect.union(delegate.previousPage.getArea(), delegate.nextPage.getArea());
            ctx.darkTextWrap(
                    new Coordinate(nav.getX(), nav.getY() + nav.getHeight() + 6),
                    nav.getWidth(),
                    Compat.translatable("menu.item_jobs.none_known")
            );
        }
        if (skillVillager == null) {
            renderTooltips(ctx, mouseX, mouseY, textArea.expandBy(4));
        }
        if (cardTooltip != null && !cardTooltip.isEmpty()) {
            // Wrapped when drawn, so a long line (a job's bonus) stays on screen.
            this.showTooltipText(cardTooltip);
        }
        if (isOverFlagBop(mouseX, mouseY)) {
            this.showTooltip(Compat.translatable("gui.flag_bop.tooltip", flagBops));
        }
        UIJob.Face learner = learner();
        if (unlockButton != null && unlockButton.visible && unlockButton.isHoveredOrFocused() && learner != null) {
            this.showTooltip(Compat.translatable("menu.item_jobs.unlock_for", learner.name()));
        }
    }

    @Override
    public boolean mouseClicked(
            double x,
            double y,
            int p_94697_
    ) {
        // A dimmed face picks who Unlock teaches.
        for (FaceBox f : faceBoxes) {
            GuiRect b = f.box();
            if (!f.face().knows() && UtilClean.isCoordInBox(x, y, b.getX(), b.getY(), b.getWidth(), b.getHeight())) {
                pickedLearner = f.face().villager();
                return true;
            }
        }
        for (ProducesMore m : producesMore) {
            GuiRect b = m.box();
            if (UtilClean.isCoordInBox(x, y, b.getX(), b.getY(), b.getWidth(), b.getHeight())) {
                if (this.minecraft != null) {
                    this.minecraft.setScreen(new JobProducesScreen(this, m.jobName(), m.produces()));
                }
                return true;
            }
        }
        @NotNull GuiRect ta = getTitleArea();
        Supplier<Boolean> in = () -> UtilClean.isCoordInBox(x, y, ta.getX(), ta.getY(), ta.getWidth(), ta.getHeight());
        if (in.get() && !requestedItem.isEmpty()) {
            AddWorkFromUIMessage m = new AddWorkFromUIMessage(requestedItem, flagPos, REJECTED);
            QuestownNetwork.sendToServer(m);
        }
        return super.mouseClicked(x, y, p_94697_);
    }

    private @NotNull GuiRect getTitleArea() {
        String sizeString = "Jobs:XXX";
        GuiRect pageArea = GuiRect.union(delegate.previousPage.getArea(), delegate.nextPage.getArea());
        pageArea = pageArea.moveUp(16);
        GuiRect textArea = GuiRect.centerTextArea(pageArea, font, sizeString);
        return textArea;
    }

    private void renderTooltips(
            RenderContext ctx,
            int mouseX,
            int mouseY,
            GuiRect textArea
    ) {
        if (UtilClean.isCoordInBox(
                mouseX,
                mouseY,
                textArea.getX(),
                textArea.getY(),
                textArea.getWidth(),
                textArea.getHeight()
        )) {
            ctx.fill(
                    textArea.getX(),
                    textArea.getY(),
                    textArea.getX() + textArea.getWidth(),
                    textArea.getY() + textArea.getHeight(),
                    0x30000000
            );
            this.showTooltipText(
                    List.of(
                            Compat.translatable("menu.item_jobs.title_tooltip"),
                            Ingredients.getName(requestedItem)
                    )
            );
        }
    }

    public boolean mouseScrolled(
            double p_94686_,
            double p_94687_,
            double p_94688_
    ) {
        return this.delegate.mouseScrolled(p_94686_, p_94687_, p_94688_, this::isMouseOver, this::mouseScrolled);
    }

    private List<Component> renderCardContent(
            RenderContext rc,
            Card<UIJob> card,
            Coordinate mouse
    ) {
        PagedCardScreen.CardCoordinates c = card.coords();
        // Where the card's top sits under the page buttons (the job board's picker), start its content below them.
        GuiRect pager = delegate.previousPage.getArea();
        int underPager = pager.getY() + pager.getHeight() - c.topY();
        if (underPager > 0) {
            c = c.shiftedDown(underPager);
        }
        UIJob d = card.data();

        int x = c.leftX();

        Function<PagedCardScreen.CardCoordinates, PagedCardScreen.CardCoordinates> scootch = (cc) -> cc.shiftedDown(12);
        Function<PagedCardScreen.CardCoordinates, PagedCardScreen.CardCoordinates> down = (cc) -> cc.shiftedDown(16);
        Function<PagedCardScreen.CardCoordinates, PagedCardScreen.CardCoordinates> down2 = (cc) -> cc.shiftedDown(24);
        Function<PagedCardScreen.CardCoordinates, PagedCardScreen.CardCoordinates> down3 = (cc) -> cc.shiftedDown(30);

        renderJobTitle(rc, d, c);

        TriFunction<CardCoordinates, List<Ingredient>, Boolean, List<Component>> renderStrip = (cc, ings, shiftRight) ->
                RenderUtil.stripOfRequestableItems(
                        (ing, coord) -> Ingredients.render(rc, ing, coord.x(), coord.y()),
                        (ing) -> ImmutableList.of(Ingredients.getName(ing)),
                        (text, coord) -> rc.darkText(text, coord.x(), coord.y()),
                        (topLeft, botRight) -> RenderUtil.highlight(rc.gui(), topLeft, botRight),
                        ings,
                        shiftRight ? cc.topLeft().shifted(64, 0) : cc.topLeft(),
                        cc.bottomRight(),
                        mouse
                );

        TriFunction<Coordinate, Coordinate, List<Ingredient>, List<Component>> renderStripFrom = (topLeft, bottomRight, ings) ->
                RenderUtil.stripOfRequestableItems(
                        (ing, coord) -> Ingredients.render(rc, ing, coord.x(), coord.y()),
                        (ing) -> ImmutableList.of(Ingredients.getName(ing)),
                        (text, coord) -> rc.darkText(text, coord.x(), coord.y()),
                        (tl, br) -> RenderUtil.highlight(rc.gui(), tl, br),
                        ings,
                        topLeft,
                        bottomRight,
                        mouse
                );

        Component itemsText = Compat.translatable("menu.item_jobs.items_used");

        int labelOffset = 5;

        rc.darkText(itemsText, x, (c = down2.apply(c)).topY() + labelOffset);

        List<Component> tt1 = renderStrip.apply(c, d.ingredients(), true);
        c = c.shiftedDown(font.lineHeight);

        // A job whose tools are all used up has no Tools row.
        List<Ingredient> tools = ToolsNotUsedUp.of(d.tools(), d.ingredients(), Ingredients::equal);
        List<Component> tt2 = null;
        if (!tools.isEmpty()) {
            Component toolsText = Compat.translatable("menu.item_jobs.tools_used");
            rc.darkText(toolsText, x, (c = down.apply(c)).topY() + labelOffset);
            tt2 = renderStrip.apply(c, tools, true);
            c = c.shiftedDown(font.lineHeight);
        }

        Component producesText = Compat.translatable("menu.item_jobs.produces");
        rc.darkText(producesText, x, (c = down.apply(c)).topY() + labelOffset);
        List<Ingredient> v = putRequestedItemFirst(Ingredients.fromItems(ImmutableList.copyOf(ProducedMatches.of(d.result(), requestedItem))));
        // A job with a bonus shows a purple star first; hovering it explains the bonus. It takes one item's slot.
        List<Component> ttBonus = null;
        int producesX = 64;
        int producesShown = PRODUCES_SHOWN;
        if (d.bonusKey() != null) {
            Coordinate star = c.topLeft().shifted(producesX, 0);
            GuiArt.getBonusStar().draw(rc, star.x(), star.y());
            if (UtilClean.isCoordInBox(mouse, star.shifted(-4, 0), star.shifted(20, 16))) {
                RenderUtil.highlight(rc.gui(), star, star.shifted(16, 16));
                ttBonus = List.of(Compat.translatable(d.bonusKey()));
            }
            producesX += 24;
            producesShown -= 1;
        }
        List<Component> tt3 = renderStripFrom.apply(
                c.topLeft().shifted(producesX, 0), c.bottomRight(), v.subList(0, Math.min(producesShown, v.size()))
        );
        if (v.size() > producesShown) {
            Coordinate moreTopLeft = c.topLeft().shifted(producesX + (24 * producesShown), 0);
            // The same box the "…" highlights on hover.
            producesMore.add(new ProducesMore(new GuiRect(moreTopLeft.x() - 4, moreTopLeft.y(), 24, 16), jobName(d), v));
            List<Component> more = RenderUtil.renderEllipsesAndReturnTooltip(
                    new RenderUtil.EllipsesData(mouse, c.topLeft().shifted(producesX, 0), producesShown, v.size()),
                    Compat.translatable("menu.item_jobs.and_others"),
                    (text, coord) -> rc.darkText(text, coord.x(), coord.y()),
                    (topLeft, botRight) -> RenderUtil.highlight(rc.gui(), topLeft, botRight)
            );
            tt3 = tt3 != null ? tt3 : more;
        }
        // The face strip below is pinned to the panel's bottom: give back the shift here.
        c = c.shiftedDown(Math.max(0, font.lineHeight - Math.max(0, underPager)));

        Component roomName = Compat.translatable("room." + d.roomNameTranslationKey().getPath());
        Component translatable = Compat.translatable("menu.item_jobs.room", roomName);
        rc.darkText(translatable, x, (c = down.apply(c)).topY());
        List<Component> tt4 = renderStrip.apply(scootch.apply(c), d.roomRecipe(), false);

        int bgX = (width - backgroundWidth) / 2;
        int bgY = (height - delegate.backgroundHeight) / 2;
        int stripHeight = Util.faceWidth * 3;
        int stripY = bgY + delegate.backgroundHeight - stripHeight - buttonHeight - 4 - (BIG_PADDING * 2);
        rc.fill(bgX, stripY, bgX + backgroundWidth, stripY + stripHeight - 2, RenderUtil.SHADOW);
        int i = 0;
        List<Component> tt5 = null;
        for (UIJob.Face face : d.faces()) {
            int stripOffset = (stripHeight - (Util.faceWidth * 2)) / 2;
            stripOffset -= 1;
            int faceX = bgX + Util.faceWidth - 3 + (Util.faceWidth * 4 * i++);
            int faceY = stripY + stripOffset;
            Util.blitFace(rc.gui(), face.villager(), faceX, faceY, 2);
            int faceSize = Util.faceWidth * 2;
            faceBoxes.add(new FaceBox(new GuiRect(faceX, faceY, faceSize, faceSize), face));
            if (!face.knows()) {
                // Dimmed: this villager can learn the job, but hasn't.
                rc.fill(faceX, faceY, faceX + faceSize, faceY + faceSize, DIMMED_FACE);
                UIJob.Face learner = d.learner(pickedLearner);
                if (skillVillager == null && learner != null && learner.villager().equals(face.villager())) {
                    outline(rc, faceX, faceY, faceSize);
                }
            }
            if (UtilClean.isCoordInBox(mouse.x(), mouse.y(), faceX, faceY, Util.faceWidth * 2, Util.faceWidth * 2)) {
                String key = face.knows() ? "menu.item_jobs.face.knows" : "menu.item_jobs.face.can_learn";
                tt5 = List.of(Compat.translatable(key, face.name()));
            }
        }
        return UtilClean.lastNonNull(ttBonus, tt1, tt2, tt3, tt4, tt5);
    }

    private static final int DIMMED_FACE = 0x99000000;
    private static final int PICKED_OUTLINE = 0xFFFFFFFF;

    private static void outline(RenderContext rc, int x, int y, int size) {
        rc.fill(x - 1, y - 1, x + size + 1, y, PICKED_OUTLINE);
        rc.fill(x - 1, y + size, x + size + 1, y + size + 1, PICKED_OUTLINE);
        rc.fill(x - 1, y, x, y + size, PICKED_OUTLINE);
        rc.fill(x + size, y, x + size + 1, y + size, PICKED_OUTLINE);
    }

    private List<Ingredient> putRequestedItemFirst(List<Ingredient> v) {
        if (Ingredients.isTag(requestedItem)) {
            return v;
        }
        if (requestedItem.isEmpty()) {
            return v;
        }
        ImmutableList.Builder<Ingredient> b = ImmutableList.builder();
        b.add(requestedItem);
        v.stream().filter(z -> !Ingredients.equal(z, requestedItem)).forEach(b::add);
        return b.build();
    }

    /** The job's name at the card's top. */
    private void renderJobTitle(
            RenderContext rc,
            UIJob d,
            PagedCardScreen.CardCoordinates card
    ) {
        // The panel's width inside its border, one text line at the card's top.
        int bgX = card.leftX() - BIG_PADDING;
        GuiRect pageArea = new GuiRect(
                bgX + borderPadding,
                card.topY() + 2,
                backgroundWidth - (2 * borderPadding),
                font.lineHeight
        );
        Component jobName = jobName(d);
        GuiRect textArea = GuiRect.centerTextArea(pageArea, font, jobName);
        rc.darkText(jobName, textArea.getX(), textArea.getY());
    }

    private static Component jobName(UIJob d) {
        return Compat.translatable(
                "menu.common.job_name",
                Jobs.getRootNameComponent(d.jobId()),
                Jobs.getVariantNameComponent(d.jobId())
        );
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public List<Rect2i> getExtraAreas() {
        return this.delegate.getExtraAreas();
    }
}
