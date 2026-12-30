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
    private static final int STRIP_X = 64;
    private static final int BONUS_STAR_SIZE = 16;
    private static final int BONUS_STAR_HOVER_MARGIN = 4;


    public static final int EXTRA_HEIGHT = 56;
    // A skill shows one card: no page selector, so the card and the panel lose its rows.
    private static final int PAGER_ROWS_HEIGHT = 2 * BIG_PADDING;
    private final List<UIJob> jobs;
    private final PagedCardScreen<UIJob> delegate;
    private @NotNull Ingredient requestedItem;
    private final BlockPos flagPos;
    private Button addButton;
    private @Nullable Button unlockButton;
    private @Nullable UUID pickedLearner;
    private final List<FaceBox> faceBoxes = new ArrayList<>();
    private static final int PICKED_OUTLINE = 0xFFFFFFFF;
    // Skill-tree mode: one skill's card, with Unlock or Switch instead of Add.
    private final @Nullable UUID skillVillager;
    private final boolean skillLocked;
    private final int flagBops;
    private final List<ProducesEllipsis> producesEllipsesThisFrame =
            new ArrayList<>();

    private record ProducesEllipsis(
            GuiRect box,
            Component jobName,
            List<Ingredient> produces
    ) {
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
        if (skillVillager == null && currentJobIsLocked()) {
            unlock();
            return;
        }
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

    private boolean currentJobIsLocked() {
        UIJob job = currentJob();
        return job != null && job.isLocked();
    }

    private @Nullable UIJob.Face learner() {
        UIJob job = currentJob();
        return job == null ? null : job.learner(pickedLearner);
    }

    private void unlock() {
        UIJob job = currentJob();
        UIJob.Face face = learner();
        if (job == null || face == null) {
            return;
        }
        QuestownNetwork.sendToServer(unlockMessage(job, face));
        this.onClose();
    }

    /**
     * Like the skill tree's Unlock: a Block of Progress from the flag if it
     * has one, else one from the player.
     */
    private Object unlockMessage(UIJob job, UIJob.Face face) {
        if (flagBops > 0) {
            return new SpendFlagBopOnSkillMessage(
                    flagPos, face.villager(), job.jobId()
            );
        }
        return new UnlockJobMessage(
                flagPos, face.villager(), job.jobId(), true
        );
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
                                : "menu.skill_details.unlock"),
                        (p_96776_) -> this.act(),
                        pageLeftX + BIG_PADDING + bopSpace,
                        pageTopY + delegate.backgroundHeight - buttonHeight - BIG_PADDING,
                        backgroundWidth - (2 * BIG_PADDING) - bopSpace,
                        buttonHeight
                )
        );
        if (skillVillager == null) {
            addUnlockButtonBesideFaces(pageLeftX);
        }
    }

    private void addUnlockButtonBesideFaces(int pageLeftX) {
        Component label = Compat.translatable("menu.skill_details.unlock");
        int w = font.width(label) + 12;
        this.unlockButton = this.addRenderableWidget(Compat.button(
                label,
                b -> this.unlock(),
                pageLeftX + backgroundWidth - BIG_PADDING - w,
                faceStripTop() + 2,
                w,
                faceStripHeight() - 6
        ));
    }

    private static int faceStripHeight() {
        return Util.faceWidth * 3;
    }

    private int faceStripTop() {
        int panelTop = (height - delegate.backgroundHeight) / 2;
        return panelTop + delegate.backgroundHeight - faceStripHeight()
                - buttonHeight - 4 - (BIG_PADDING * 2);
    }

    @Override
    protected void renderPrologue(
            RenderContext ctx,
            int mouseX,
            int mouseY,
            float partialTicks
    ) {
        updateActionButtons();
        this.producesEllipsesThisFrame.clear();
        this.faceBoxes.clear();
    }

    /** A locked card's main button is Unlock, so it has no Unlock by faces. */
    private void updateActionButtons() {
        boolean locked = skillVillager == null && currentJobIsLocked();
        this.addButton.visible = skillVillager != null || locked
                || !getFirst().isEmpty();
        if (skillVillager == null) {
            this.addButton.setMessage(Compat.translatable(locked
                    ? "menu.skill_details.unlock"
                    : "menu.item_jobs.add_to_work_requests"));
        }
        if (this.unlockButton != null) {
            this.unlockButton.visible = learner() != null && !locked;
        }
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
            this.showTooltipText(cardTooltip);
        }
        if (isOverFlagBop(mouseX, mouseY)) {
            this.showTooltip(Compat.translatable("gui.flag_bop.tooltip", flagBops));
        }
        showUnlockTooltipIfHovered();
    }

    @Override
    public boolean mouseClicked(
            double x,
            double y,
            int p_94697_
    ) {
        if (pickLearnerFromDimmedFaceAt(x, y)) {
            return true;
        }
        if (openProducesListAt(x, y)) {
            return true;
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
        int pageButtonOverlap = pageButtonOverlap(c);
        c = c.shiftedDown(pageButtonOverlap);
        UIJob d = card.data();

        int x = c.leftX();

        Function<PagedCardScreen.CardCoordinates, PagedCardScreen.CardCoordinates> scootch = (cc) -> cc.shiftedDown(12);
        Function<PagedCardScreen.CardCoordinates, PagedCardScreen.CardCoordinates> down = (cc) -> cc.shiftedDown(16);
        Function<PagedCardScreen.CardCoordinates, PagedCardScreen.CardCoordinates> down2 = (cc) -> cc.shiftedDown(24);
        Function<PagedCardScreen.CardCoordinates, PagedCardScreen.CardCoordinates> down3 = (cc) -> cc.shiftedDown(30);

        renderJobTitle(rc, d, c);

        TriFunction<CardCoordinates, List<Ingredient>, Boolean, List<Component>> renderStrip = (cc, ings, shiftRight) ->
                renderItemStrip(
                        rc,
                        shiftRight ? cc.topLeft().shifted(STRIP_X, 0)
                                : cc.topLeft(),
                        cc.bottomRight(),
                        ings,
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
        List<Component> tt3 = renderProducesRow(
                rc, c, v, d.bonusKey(), jobName(d), mouse
        );
        int gapAbovePinnedFaceStrip = Math.max(
                0, font.lineHeight - pageButtonOverlap
        );
        c = c.shiftedDown(gapAbovePinnedFaceStrip);

        Component roomName = Compat.translatable("room." + d.roomNameTranslationKey().getPath());
        Component translatable = Compat.translatable("menu.item_jobs.room", roomName);
        rc.darkText(translatable, x, (c = down.apply(c)).topY());
        List<Component> tt4 = renderStrip.apply(scootch.apply(c), d.roomRecipe(), false);

        int bgX = (width - backgroundWidth) / 2;
        int stripHeight = faceStripHeight();
        int stripY = faceStripTop();
        rc.fill(bgX, stripY, bgX + backgroundWidth, stripY + stripHeight - 2, RenderUtil.SHADOW);
        int i = 0;
        List<Component> tt5 = null;
        for (UIJob.Face face : d.faces()) {
            int stripOffset = (stripHeight - (Util.faceWidth * 2)) / 2;
            stripOffset -= 1;
            int faceX = bgX + Util.faceWidth - 3 + (Util.faceWidth * 4 * i++);
            int faceY = stripY + stripOffset;
            Util.blitFace(rc.gui(), face.villager(), faceX, faceY, 2);
            rememberAndDimFace(rc, d, face, faceX, faceY);
            if (UtilClean.isCoordInBox(mouse.x(), mouse.y(), faceX, faceY, Util.faceWidth * 2, Util.faceWidth * 2)) {
                String key = face.knows() ? "menu.item_jobs.face.knows" : "menu.item_jobs.face.can_learn";
                tt5 = List.of(Compat.translatable(key, face.name()));
            }
        }
        return UtilClean.lastNonNull(tt1, tt2, tt3, tt4, tt5);
    }

    private @Nullable List<Component> renderProducesRow(
            RenderContext rc,
            CardCoordinates row,
            List<Ingredient> produced,
            @Nullable String bonusKey,
            Component jobName,
            Coordinate mouse
    ) {
        Coordinate start = row.topLeft().shifted(STRIP_X, 0);
        if (bonusKey == null) {
            return renderProducedItems(
                    rc, start, row.bottomRight(), produced, PRODUCES_SHOWN,
                    jobName, mouse
            );
        }
        List<Component> starTip = renderBonusStar(rc, start, mouse, bonusKey);
        Coordinate afterStar = start.shifted(
                BONUS_STAR_SIZE + 2 * BONUS_STAR_HOVER_MARGIN, 0
        );
        List<Component> itemsTip = renderProducedItems(
                rc, afterStar, row.bottomRight(), produced, PRODUCES_SHOWN - 1,
                jobName, mouse
        );
        return UtilClean.lastNonNull(starTip, itemsTip);
    }

    private @Nullable List<Component> renderProducedItems(
            RenderContext rc,
            Coordinate topLeft,
            Coordinate bottomRight,
            List<Ingredient> produced,
            int shown,
            Component jobName,
            Coordinate mouse
    ) {
        List<Ingredient> visible = produced.subList(
                0, Math.min(shown, produced.size())
        );
        List<Component> itemTip = renderItemStrip(
                rc, topLeft, bottomRight, visible, mouse
        );
        if (produced.size() <= shown) {
            return itemTip;
        }
        rememberProducesMore(topLeft, shown, jobName, produced);
        List<Component> moreTip = RenderUtil.renderEllipsesAndReturnTooltip(
                new RenderUtil.EllipsesData(
                        mouse, topLeft, shown, produced.size()
                ),
                Compat.translatable("menu.item_jobs.and_others"),
                (text, coord) -> rc.darkText(text, coord.x(), coord.y()),
                (tl, br) -> RenderUtil.highlight(rc.gui(), tl, br)
        );
        return itemTip != null ? itemTip : moreTip;
    }

    private void showUnlockTooltipIfHovered() {
        UIJob.Face learner = learner();
        if (learner == null || !isUnlockHovered()) {
            return;
        }
        this.showTooltip(Compat.translatable(
                "menu.item_jobs.unlock_for", learner.name()
        ));
    }

    private boolean isUnlockHovered() {
        if (skillVillager != null) {
            return false;
        }
        Button unlock = currentJobIsLocked() ? addButton : unlockButton;
        return unlock != null && unlock.visible && unlock.isHoveredOrFocused();
    }

    private boolean pickLearnerFromDimmedFaceAt(double x, double y) {
        for (FaceBox f : faceBoxes) {
            if (!f.face().knows() && f.box().contains(x, y)) {
                pickedLearner = f.face().villager();
                return true;
            }
        }
        return false;
    }

    private boolean openProducesListAt(double x, double y) {
        for (ProducesEllipsis e : producesEllipsesThisFrame) {
            if (!e.box().contains(x, y)) {
                continue;
            }
            if (this.minecraft != null) {
                this.minecraft.setScreen(
                        new JobProducesScreen(this, e.jobName(), e.produces())
                );
            }
            return true;
        }
        return false;
    }

    private void rememberProducesMore(
            Coordinate stripStart,
            int shown,
            Component jobName,
            List<Ingredient> produced
    ) {
        Coordinate ellipsis = stripStart.shifted(24 * shown, 0);
        GuiRect sameBoxAsHover = new GuiRect(
                ellipsis.x() - 4, ellipsis.y(), 24, 16
        );
        producesEllipsesThisFrame.add(
                new ProducesEllipsis(sameBoxAsHover, jobName, produced)
        );
    }

    private static @Nullable List<Component> renderItemStrip(
            RenderContext rc,
            Coordinate topLeft,
            Coordinate bottomRight,
            List<Ingredient> items,
            Coordinate mouse
    ) {
        return RenderUtil.stripOfRequestableItems(
                (ing, at) -> Ingredients.render(rc, ing, at.x(), at.y()),
                (ing) -> ImmutableList.of(Ingredients.getName(ing)),
                (text, at) -> rc.darkText(text, at.x(), at.y()),
                (tl, br) -> RenderUtil.highlight(rc.gui(), tl, br),
                items,
                topLeft,
                bottomRight,
                mouse
        );
    }

    private int pageButtonOverlap(PagedCardScreen.CardCoordinates card) {
        GuiRect pager = delegate.previousPage.getArea();
        return Math.max(0, pager.getY() + pager.getHeight() - card.topY());
    }

    private static @Nullable List<Component> renderBonusStar(
            RenderContext rc,
            Coordinate star,
            Coordinate mouse,
            String bonusKey
    ) {
        GuiArt.getBonusStar().draw(rc, star.x(), star.y());
        boolean hovered = UtilClean.isCoordInBox(
                mouse,
                star.shifted(-BONUS_STAR_HOVER_MARGIN, 0),
                star.shifted(
                        BONUS_STAR_SIZE + BONUS_STAR_HOVER_MARGIN,
                        BONUS_STAR_SIZE
                )
        );
        if (!hovered) {
            return null;
        }
        Coordinate starEnd = star.shifted(BONUS_STAR_SIZE, BONUS_STAR_SIZE);
        RenderUtil.highlight(rc.gui(), star, starEnd);
        return List.of(Compat.translatable(bonusKey));
    }

    private void rememberAndDimFace(
            RenderContext rc,
            UIJob job,
            UIJob.Face face,
            int faceX,
            int faceY
    ) {
        int size = Util.faceWidth * 2;
        GuiRect box = new GuiRect(faceX, faceY, size, size);
        faceBoxes.add(new FaceBox(box, face));
        if (face.knows()) {
            return;
        }
        rc.fill(faceX, faceY, faceX + size, faceY + size, 0x99000000);
        if (isPickedLearner(job, face)) {
            outline(rc, faceX, faceY, size);
        }
    }

    private boolean isPickedLearner(UIJob job, UIJob.Face face) {
        UIJob.Face learner = job.learner(pickedLearner);
        return skillVillager == null
                && learner != null
                && learner.villager().equals(face.villager());
    }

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

    private void renderJobTitle(
            RenderContext rc,
            UIJob d,
            PagedCardScreen.CardCoordinates card
    ) {
        int panelLeftX = card.leftX() - BIG_PADDING;
        GuiRect titleRow = new GuiRect(
                panelLeftX + borderPadding,
                card.topY() + 2,
                backgroundWidth - (2 * borderPadding),
                font.lineHeight
        );
        Component jobName = jobName(d);
        GuiRect textArea = GuiRect.centerTextArea(titleRow, font, jobName);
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
