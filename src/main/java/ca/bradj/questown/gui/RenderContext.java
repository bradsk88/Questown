package ca.bradj.questown.gui;

import ca.bradj.questown.core.Coordinate;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Version-neutral handle over the render argument (a {@code GuiGraphics} in 1.20.6, a
 * {@code PoseStack} in 1.19.2): screens and widget helpers name only this.
 */
public record RenderContext(
        Font font,
        ItemRenderer itemRenderer,
        PoseStack gui
) {
    /** Fills the font from the running client. */
    public RenderContext(
            ItemRenderer itemRenderer,
            PoseStack gui
    ) {
        this(Minecraft.getInstance().font, itemRenderer, gui);
    }

    // -- transforms
    public PoseStack pose() {
        return gui;
    }

    // Legacy name kept for existing callers.
    public PoseStack stack() {
        return gui;
    }

    // -- fills
    public void fill(int x1, int y1, int x2, int y2, int color) {
        GuiComponent.fill(gui, x1, y1, x2, y2, color);
    }

    public void fillGradient(int x1, int y1, int x2, int y2, int top, int bottom) {
        GRADIENT.fill(gui, x1, y1, x2, y2, top, bottom);
    }

    // -- text
    public void text(FormattedCharSequence text, int x, int y, int color, boolean shadow) {
        if (shadow) {
            font.drawShadow(gui, text, x, y, color);
        } else {
            font.draw(gui, text, x, y, color);
        }
    }

    public void text(String text, int x, int y, int color, boolean shadow) {
        if (shadow) {
            font.drawShadow(gui, text, x, y, color);
        } else {
            font.draw(gui, text, x, y, color);
        }
    }

    public void text(Component text, int x, int y, int color, boolean shadow) {
        if (shadow) {
            font.drawShadow(gui, text, x, y, color);
        } else {
            font.draw(gui, text, x, y, color);
        }
    }

    public void darkText(FormattedCharSequence text, int x, int y) {
        font.draw(gui, text, x, y, 0xFF404040);
    }

    public void darkText(String text, int x, int y) {
        font.draw(gui, text, x, y, 0xFF404040);
    }

    public void darkText(Component text, int x, int y) {
        font.draw(gui, text, x, y, 0xFF404040);
    }

    /** {@link #darkText} centred on {@code centerX}: the body-text look, not a shadowed title. */
    public void centeredDark(FormattedCharSequence text, int centerX, int y) {
        font.draw(gui, text, centerX - font.width(text) / 2, y, 0xFF404040);
    }

    public void lightText(String text, int x, int y) {
        font.drawShadow(gui, text, x, y, 0xFFFFFFFF);
    }

    public void centered(Component text, int centerX, int y, int color) {
        GuiComponent.drawCenteredString(gui, font, text, centerX, y, color);
    }

    public void centered(String text, int centerX, int y, int color) {
        GuiComponent.drawCenteredString(gui, font, text, centerX, y, color);
    }

    public void centered(FormattedCharSequence text, int centerX, int y, int color) {
        GuiComponent.drawCenteredString(gui, font, text, centerX, y, color);
    }

    // -- items
    public void renderItem(ItemStack stack, int x, int y) {
        withPoseOnModelView(() -> itemRenderer.renderAndDecorateItem(stack, x, y));
    }

    public void renderItemDecorations(ItemStack stack, int x, int y) {
        withPoseOnModelView(() -> itemRenderer.renderGuiItemDecorations(font, stack, x, y));
    }

    public void renderItemAndDecorations(ItemStack stack, int x, int y) {
        withPoseOnModelView(() -> {
            itemRenderer.renderAndDecorateItem(stack, x, y);
            itemRenderer.renderGuiItemDecorations(font, stack, x, y);
        });
    }

    /**
     * An item at a fraction of its brightness, like a locked skill's icon. 1.19.2's
     * renderGuiItem resets the shader colour before it draws, so the shade goes on each vertex.
     */
    public void renderItemShaded(ItemStack stack, int x, int y, float shade) {
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = itemRenderer.getModel(stack, null, mc.player, 0);
        withPoseOnModelView(() -> {
            mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).setFilter(false, false);
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_BLOCKS);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            // Same placement as renderGuiItem: a 16px item centred in the slot, y up.
            PoseStack modelView = RenderSystem.getModelViewStack();
            modelView.pushPose();
            modelView.translate(x, y, 100f + itemRenderer.blitOffset);
            modelView.translate(8, 8, 0);
            modelView.scale(1f, -1f, 1f);
            modelView.scale(16f, 16f, 16f);
            RenderSystem.applyModelViewMatrix();
            MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
            boolean flat = !model.usesBlockLight();
            if (flat) {
                Lighting.setupForFlatItems();
            }
            itemRenderer.render(
                    stack, ItemTransforms.TransformType.GUI, false, new PoseStack(),
                    type -> new ShadedVertices(buffers.getBuffer(type), shade),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, model
            );
            buffers.endBatch();
            RenderSystem.enableDepthTest();
            if (flat) {
                Lighting.setupFor3DItems();
            }
            modelView.popPose();
            RenderSystem.applyModelViewMatrix();
        });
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

    /**
     * 1.19.2's item renderer draws through the model-view stack, not this pose,
     * so items follow a translated pane only if the pose is applied there too.
     */
    private void withPoseOnModelView(Runnable draw) {
        PoseStack modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.mulPoseMatrix(gui.last().pose());
        com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
        draw.run();
        modelView.popPose();
        com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
    }

    // Vanilla's own checkbox art. 1.19.2 has no sprite atlas: the
    // 64x64 checkbox sheet holds 20x20 cells, u 0/20 = plain/highlighted, v 0/20 = off/on.
    private static final ResourceLocation CHECKBOX = new ResourceLocation("textures/gui/checkbox.png");

    public void checkbox(int x, int y, int size, boolean checked, boolean hovered) {
        com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0, CHECKBOX);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        GuiComponent.blit(gui, x, y, size, size, hovered ? 20 : 0, checked ? 20 : 0, 20, 20, 64, 64);
    }

    // -- textures
    /** A region of a 256x256 texture sheet at 1:1. */
    public void blit(ResourceLocation texture, int x, int y, int u, int v, int width, int height) {
        com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0, texture);
        GuiComponent.blit(gui, x, y, u, v, width, height, 256, 256);
    }

    /** A region of a texture of the given size at 1:1. */
    public void blit(ResourceLocation texture, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
        com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0, texture);
        GuiComponent.blit(gui, x, y, u, v, width, height, textureWidth, textureHeight);
    }

    public void enableScissor(int x1, int y1, int x2, int y2) {
        GuiComponent.enableScissor(x1, y1, x2, y2);
    }

    public void disableScissor() {
        GuiComponent.disableScissor();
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

    private static final Gradient GRADIENT = new Gradient();

    /** 1.19.2's fillGradient is a protected GuiComponent instance method. */
    private static final class Gradient extends GuiComponent {
        void fill(PoseStack pose, int x1, int y1, int x2, int y2, int top, int bottom) {
            fillGradient(pose, x1, y1, x2, y2, top, bottom);
        }
    }
}
