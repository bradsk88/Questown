package ca.bradj.questown.gui;

import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.mc.IconButton;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Everything a job is known to produce, laid out like {@link AddWorkScreen}'s grid but with
 * nothing to click: the job card's "…" opens it, and closing it goes back to the card.
 */
public class JobProducesScreen extends CompatScreen {
    private static final int backgroundWidth = 176;
    private static final int backgroundHeight = 166;
    private static final int borderPadding = 6;

    private static final int buttonWidth = 13;
    private static final int buttonHeight = 13;

    private static final int TEXT_COLOR = 0xFF404040;

    private static final int PAGE_PADDING = 10;
    private static final int TITLE_LINE_HEIGHT = 9;

    private static final int GRID_COLUMNS = 8;
    private static final int GRID_ROWS = 7;
    private static final int SLOTS_PER_PAGE = GRID_COLUMNS * GRID_ROWS;

    private final @Nullable Screen parent;
    private final Component jobName;
    private final List<Ingredient> produces;
    private final NineSlice background;
    private final IconButton nextPage;
    private final IconButton previousPage;

    private int currentPage = 0;

    public JobProducesScreen(
            @Nullable Screen parent,
            Component jobName,
            List<Ingredient> produces
    ) {
        super(Compat.translatable("menu.job_produces.title", jobName));
        this.parent = parent;
        this.jobName = jobName;
        this.produces = ImmutableList.copyOf(produces);
        this.background = GuiArt.getRecipeGuiBackground();
        this.nextPage = GuiArt.iconButton(
                0, 0, buttonWidth, buttonHeight, GuiArt.getArrowNext(), b -> nextPage()
        );
        this.previousPage = GuiArt.iconButton(
                0, 0, buttonWidth, buttonHeight, GuiArt.getArrowPrevious(), b -> previousPage()
        );
    }

    private int totalPages() {
        return Pages.count(produces.size(), SLOTS_PER_PAGE);
    }

    @Override
    protected void init() {
        super.init();
        int y = (this.height - backgroundHeight) / 2;
        int pageStringY = y + borderPadding;
        int x = ((this.width - backgroundWidth) / 2);
        this.previousPage.x = x + borderPadding;
        this.previousPage.y = pageStringY;
        this.nextPage.x = x + backgroundWidth - buttonWidth - borderPadding;
        this.nextPage.y = pageStringY;
        // One page needs no page arrows.
        if (totalPages() > 1) {
            this.addRenderableWidget(this.previousPage);
            this.addRenderableWidget(this.nextPage);
        }
    }

    @Override
    protected void renderScreenSurface(
            RenderContext ctx,
            int mouseX,
            int mouseY,
            float partialTicks
    ) {
        int x = (this.width - backgroundWidth) / 2;
        int y = (this.height - backgroundHeight) / 2;
        this.background.draw(ctx, x, y, backgroundWidth, backgroundHeight);
    }

    @Override
    protected void renderScreenContent(
            RenderContext ctx,
            int mouseX,
            int mouseY,
            float partialTicks
    ) {
        int x = ((this.width - backgroundWidth) / 2);
        int y = (this.height - backgroundHeight) / 2;

        if (totalPages() > 1) {
            renderPageNum(ctx, x);
        }

        y = y + (3 * PAGE_PADDING);
        x = x + PAGE_PADDING;

        // A long job name wraps inside the panel; the grid moves down under it.
        List<FormattedCharSequence> title = ctx.split(
                Compat.translatable("menu.job_produces.title", jobName), backgroundWidth - 3 * PAGE_PADDING
        );
        for (int i = 0; i < title.size(); i++) {
            ctx.text(title.get(i), x + PAGE_PADDING, y - 10 + i * TITLE_LINE_HEIGHT, TEXT_COLOR, false);
        }
        y = y + (title.size() - 1) * TITLE_LINE_HEIGHT;

        List<Ingredient> page = Pages.slice(produces, currentPage, SLOTS_PER_PAGE);
        for (int i = 0; i < page.size(); i++) {
            Ingredient ing = page.get(i);
            int iconX = x + 8 + (i % GRID_COLUMNS) * 18;
            int iconY = y + (i / GRID_COLUMNS) * 16;
            Ingredients.render(ctx, ing, iconX, iconY + 1);
            if (mouseX >= iconX && mouseY >= iconY && mouseX < iconX + 16 && mouseY < iconY + 17) {
                ctx.fill(iconX, iconY + 1, iconX + 16, iconY + 17, 0x80FFFFFF);
                this.showTooltip(Ingredients.getName(ing));
            }
        }
    }

    private void renderPageNum(
            RenderContext ctx,
            int x
    ) {
        ctx.fill(
                x + borderPadding + buttonWidth,
                nextPage.y,
                x + backgroundWidth - borderPadding - buttonWidth,
                nextPage.y + buttonHeight,
                0x30000000
        );
        String pageString = "Page " + (currentPage + 1) + " / " + totalPages();
        GuiRect pageArea = GuiRect.union(previousPage.getArea(), nextPage.getArea());
        GuiRect textArea = GuiRect.centerTextArea(pageArea, this.font, pageString);
        ctx.lightText(pageString, textArea.getX(), textArea.getY());
    }

    private void nextPage() {
        if (currentPage < totalPages() - 1) {
            currentPage++;
        }
    }

    private void previousPage() {
        if (currentPage > 0) {
            currentPage--;
        }
    }

    @Override
    public boolean mouseScrolled(
            double scrollX,
            double scrollY,
            double scrollDelta
    ) {
        if (scrollDelta < 0) {
            this.nextPage();
            return true;
        } else if (scrollDelta > 0) {
            this.previousPage();
            return true;
        }
        return false;
    }

    @Override
    public void onClose() {
        if (this.minecraft != null && parent != null) {
            this.minecraft.setScreen(parent);
            return;
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
