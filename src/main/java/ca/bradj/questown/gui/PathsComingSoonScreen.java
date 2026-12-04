package ca.bradj.questown.gui;

import ca.bradj.questown.core.Coordinate;
import ca.bradj.questown.mc.Compat;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.renderer.Rect2i;

import java.util.List;

/** Shown to each player once their town finishes its quest path, saying more paths are coming in a later update. */
public class PathsComingSoonScreen extends CompatScreen {

    private static final int backgroundWidth = 176;
    private static final int backgroundHeight = 110;
    private static final int PAGE_PADDING = 10;

    private final NineSlice background;

    private int pageTopY;
    private int pageLeftX;

    public PathsComingSoonScreen() {
        super(Compat.translatable("menu.paths_coming_soon.title"));
        this.background = GuiArt.getRecipeGuiBackground();
    }

    @Override
    protected void init() {
        this.pageTopY = ((this.height - backgroundHeight) / 2) + PAGE_PADDING;
        this.pageLeftX = ((this.width - backgroundWidth) / 2);

        int buttonHeight = (2 * font.lineHeight) + 2;
        int buttonWidth = backgroundWidth - (2 * PAGE_PADDING);
        int buttonY = pageTopY + backgroundHeight - (2 * PAGE_PADDING) - buttonHeight;
        this.addRenderableWidget(Compat.button(
                Compat.translatable("menu.paths_coming_soon.close"),
                (b) -> this.onClose(),
                pageLeftX + PAGE_PADDING, buttonY, buttonWidth, buttonHeight
        ));
    }

    @Override
    protected void renderPrologue(RenderContext ctx, int mouseX, int mouseY, float partialTicks) {
        ctx.fillGradient(0, 0, this.width, this.height, -1072689136, -804253680);
    }

    @Override
    protected void renderScreenSurface(RenderContext ctx, int mouseX, int mouseY, float partialTicks) {
        int x = (this.width - backgroundWidth) / 2;
        int y = (this.height - backgroundHeight) / 2;
        this.background.draw(ctx, x, y, backgroundWidth, backgroundHeight);
    }

    @Override
    protected void renderScreenContent(RenderContext ctx, int mouseX, int mouseY, float partialTicks) {
        int textX = pageLeftX + PAGE_PADDING;
        ctx.darkText(title, textX, pageTopY);
        ctx.darkTextWrap(
                new Coordinate(textX, pageTopY + (2 * font.lineHeight)),
                backgroundWidth - (2 * PAGE_PADDING),
                Compat.translatable("menu.paths_coming_soon.message")
        );
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public List<Rect2i> getExtraAreas() {
        int x = (this.width - backgroundWidth) / 2;
        int y = (this.height - backgroundHeight) / 2;
        return ImmutableList.of(new Rect2i(x, y, backgroundWidth, backgroundHeight));
    }
}
