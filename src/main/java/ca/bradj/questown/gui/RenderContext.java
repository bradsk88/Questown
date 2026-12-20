package ca.bradj.questown.gui;

import ca.bradj.questown.core.Coordinate;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Version-neutral handle over the render argument (a {@code GuiGraphics} in 1.20.6, a
 * {@code PoseStack} in 1.19.2): screens and widget helpers name only this.
 */
public record RenderContext(
        Font font,
        ItemRenderer itemRenderer,
        GuiGraphics gui
) {
    /** Construction that fills the font from the running client (pre-existing two-arg sites). */
    public RenderContext(
            ItemRenderer itemRenderer,
            GuiGraphics gui
    ) {
        this(Minecraft.getInstance().font, itemRenderer, gui);
    }

    // -- transforms
    public PoseStack pose() {
        return gui.pose();
    }

    // Legacy name kept for existing callers.
    public PoseStack stack() {
        return gui.pose();
    }

    // -- fills
    public void fill(int x1, int y1, int x2, int y2, int color) {
        gui.fill(x1, y1, x2, y2, color);
    }

    public void fillGradient(int x1, int y1, int x2, int y2, int top, int bottom) {
        gui.fillGradient(x1, y1, x2, y2, top, bottom);
    }

    // -- text
    public void text(FormattedCharSequence text, int x, int y, int color, boolean shadow) {
        gui.drawString(font, text, x, y, color, shadow);
    }

    public void text(String text, int x, int y, int color, boolean shadow) {
        gui.drawString(font, text, x, y, color, shadow);
    }

    public void text(Component text, int x, int y, int color, boolean shadow) {
        gui.drawString(font, text, x, y, color, shadow);
    }

    public void darkText(FormattedCharSequence text, int x, int y) {
        gui.drawString(font, text, x, y, 0xFF404040, false);
    }

    public void darkText(String text, int x, int y) {
        gui.drawString(font, text, x, y, 0xFF404040, false);
    }

    public void darkText(Component text, int x, int y) {
        gui.drawString(font, text, x, y, 0xFF404040, false);
    }

    /** {@link #darkText} centred on {@code centerX}: the body-text look, not a shadowed title. */
    public void centeredDark(FormattedCharSequence text, int centerX, int y) {
        gui.drawString(font, text, centerX - font.width(text) / 2, y, 0xFF404040, false);
    }

    public void lightText(String text, int x, int y) {
        gui.drawString(font, text, x, y, 0xFFFFFFFF, true);
    }

    public void centered(Component text, int centerX, int y, int color) {
        gui.drawCenteredString(font, text, centerX, y, color);
    }

    public void centered(String text, int centerX, int y, int color) {
        gui.drawCenteredString(font, text, centerX, y, color);
    }

    public void centered(FormattedCharSequence text, int centerX, int y, int color) {
        gui.drawCenteredString(font, text, centerX, y, color);
    }

    // -- items
    public void renderItem(ItemStack stack, int x, int y) {
        gui.renderItem(stack, x, y);
    }

    public void renderItemDecorations(ItemStack stack, int x, int y) {
        gui.renderItemDecorations(font, stack, x, y);
    }

    public void renderItemAndDecorations(ItemStack stack, int x, int y) {
        gui.renderItem(stack, x, y);
        gui.renderItemDecorations(font, stack, x, y);
    }

    /**
     * An item at a fraction of its brightness, like a locked skill's icon. Draws as
     * {@link GuiGraphics#renderItem(ItemStack, int, int)} does, with the shade on each vertex.
     */
    public void renderItemShaded(ItemStack stack, int x, int y, float shade) {
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = itemRenderer.getModel(stack, mc.level, mc.player, 0);
        PoseStack pose = gui.pose();
        pose.pushPose();
        pose.translate(x + 8, y + 8, 150);
        pose.mulPoseMatrix(new Matrix4f().scaling(1f, -1f, 1f));
        pose.scale(16f, 16f, 16f);
        boolean flat = !model.usesBlockLight();
        if (flat) {
            Lighting.setupForFlatItems();
        }
        MultiBufferSource.BufferSource buffers = gui.bufferSource();
        itemRenderer.render(
                stack, ItemDisplayContext.GUI, false, pose,
                type -> new ShadedVertices(buffers.getBuffer(type), shade),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, model
        );
        gui.flush();
        if (flat) {
            Lighting.setupFor3DItems();
        }
        pose.popPose();
    }

    /** Passes vertices through with their colour scaled by {@code shade}. */
    private record ShadedVertices(VertexConsumer inner, float shade) implements VertexConsumer {
        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            inner.vertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            inner.color((int) (r * shade), (int) (g * shade), (int) (b * shade), a);
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            inner.uv(u, v);
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            inner.overlayCoords(u, v);
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            inner.uv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            inner.normal(x, y, z);
            return this;
        }

        @Override
        public void endVertex() {
            inner.endVertex();
        }

        @Override
        public void defaultColor(int r, int g, int b, int a) {
            inner.defaultColor((int) (r * shade), (int) (g * shade), (int) (b * shade), a);
        }

        @Override
        public void unsetDefaultColor() {
            inner.unsetDefaultColor();
        }
    }

    // Vanilla's own checkbox art (1.20.6 sprite atlas), so a toggle looks like a vanilla control
    // (docs/ui-principles.md 1). Vanilla itself draws the 20x20 sprite scaled to its box size.
    // 1.20.1 has no GUI sprite atlas: the 64x64 checkbox sheet holds 20x20 cells, u 0/20 =
    // plain/highlighted, v 0/20 = off/on.
    private static final ResourceLocation CHECKBOX = new ResourceLocation("textures/gui/checkbox.png");

    public void checkbox(int x, int y, int size, boolean checked, boolean hovered) {
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        gui.blit(CHECKBOX, x, y, size, size, hovered ? 20 : 0, checked ? 20 : 0, 20, 20, 64, 64);
    }

    // -- textures
    /** A region of a 256x256 texture sheet at 1:1. */
    public void blit(ResourceLocation texture, int x, int y, int u, int v, int width, int height) {
        gui.blit(texture, x, y, u, v, width, height);
    }

    /** A region of a texture of the given size at 1:1. */
    public void blit(ResourceLocation texture, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
        gui.blit(texture, x, y, u, v, width, height, textureWidth, textureHeight);
    }

    public void enableScissor(int x1, int y1, int x2, int y2) {
        gui.enableScissor(x1, y1, x2, y2);
    }

    public void disableScissor() {
        gui.disableScissor();
    }

    public void renderWidget(Button widget, int mouseX, int mouseY, float partialTicks) {
        widget.render(gui, mouseX, mouseY, partialTicks);
    }

    // -- text geometry
    public List<FormattedCharSequence> split(Component text, int width) {
        return font.split(text, width);
    }

    // -- wrapped text (routes through Compat so the gui-lint capture hook is preserved)
    public int darkTextWrap(Coordinate topLeft, int width, Component text) {
        return ca.bradj.questown.mc.Compat.drawDarkTextWrap(font, gui, topLeft, width, text);
    }

    public int redTextWrap(Coordinate topLeft, int width, Component text) {
        return ca.bradj.questown.mc.Compat.drawRedTextWrap(font, gui, topLeft, width, text);
    }

    public int textWrap(Coordinate topLeft, int width, Component text, int color) {
        return ca.bradj.questown.mc.Compat.drawTextWrap(font, gui, topLeft, width, text, color, false);
    }
}
