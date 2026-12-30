package ca.bradj.questown.gui;

import com.google.common.base.Suppliers;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.Supplier;

/**
 * The flag's gift tab icon: vanilla's chest model in its Christmas texture,
 * drawn all year as a 16 px GUI item in the chest item's GUI pose. Vanilla's
 * chest item can't be drawn instead: it picks that texture by date.
 */
final class GiftTabIcon {

    private static final float CHEST_FACING_DEGREES = 180;
    private static final float GUI_ITEM_SIZE = 16;
    private static final float GUI_ITEM_Z = 100;

    private static final Supplier<ModelPart> CHEST_MODEL = Suppliers.memoize(
            () -> Minecraft.getInstance().getEntityModels()
                    .bakeLayer(ModelLayers.CHEST)
    );

    private GiftTabIcon() {
    }

    static void draw(RenderContext rc, int x, int y) {
        rc.withPoseOnModelView(() -> drawOnModelView(x, y));
    }

    private static void drawOnModelView(int x, int y) {
        Minecraft mc = Minecraft.getInstance();
        PoseStack modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        float half = GUI_ITEM_SIZE / 2;
        float z = GUI_ITEM_Z + mc.getItemRenderer().blitOffset;
        modelView.translate(x + half, y + half, z);
        modelView.scale(GUI_ITEM_SIZE, -GUI_ITEM_SIZE, GUI_ITEM_SIZE);
        RenderSystem.applyModelViewMatrix();
        renderChristmasChest(mc);
        RenderSystem.enableDepthTest();
        modelView.popPose();
        RenderSystem.applyModelViewMatrix();
    }

    private static void renderChristmasChest(Minecraft mc) {
        MultiBufferSource.BufferSource buffers =
                mc.renderBuffers().bufferSource();
        VertexConsumer vertices = Sheets.CHEST_XMAS_LOCATION
                .buffer(buffers, RenderType::entityCutout);
        CHEST_MODEL.get().render(chestItemPose(mc), vertices,
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        buffers.endBatch();
    }

    private static PoseStack chestItemPose(Minecraft mc) {
        PoseStack pose = new PoseStack();
        chestItemGuiTransform(mc).apply(false, pose);
        pose.mulPose(Vector3f.YP.rotationDegrees(-CHEST_FACING_DEGREES));
        pose.translate(-0.5, -0.5, -0.5);
        return pose;
    }

    private static ItemTransform chestItemGuiTransform(Minecraft mc) {
        ItemStack chest = new ItemStack(Items.CHEST);
        return mc.getItemRenderer().getModel(chest, null, null, 0)
                .getTransforms().gui;
    }
}
