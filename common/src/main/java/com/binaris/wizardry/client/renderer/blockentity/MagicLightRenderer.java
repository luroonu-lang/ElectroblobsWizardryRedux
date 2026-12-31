package com.binaris.wizardry.client.renderer.blockentity;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.api.client.util.ClientUtils;
import com.binaris.wizardry.content.blockentity.MagicLightBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.Random;

/// Draws the magic light: a flare that always faces the camera plus a ball of slowly turning rays. Port of the 1.12.2
/// `RenderMagicLight`; the per-ray random values now come from the block position instead of being saved to NBT.
public class MagicLightRenderer implements BlockEntityRenderer<MagicLightBlockEntity> {
    public static final ResourceLocation FLARE_TEXTURE = WizardryMainMod.location("textures/entity/light/flare.png");
    private static final int RAY_COUNT = 30;
    private static final float RAY_LENGTH = 0.5f;
    private static final float FLARE_SIZE = 0.6f;

    public MagicLightRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(MagicLightBlockEntity light, float partialTick, PoseStack poseStack, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        float scale = ClientUtils.smoothScaleFactor(light.getLifetime() > 0 ? light.getLifetime() : -1, light.timer, partialTick, 10, 10);
        renderLight(poseStack, buffers, light.timer + partialTick, scale, light.getBlockPos().asLong());
        poseStack.popPose();
    }

    /// Draws a magic light at the origin of the given pose stack.
    ///
    /// @param age  the age of the light in ticks, which turns its rays
    /// @param seed decides how the rays are arranged
    public static void renderLight(PoseStack poseStack, MultiBufferSource buffers, float age, float scale, long seed) {
        poseStack.pushPose();
        poseStack.scale(scale, scale, scale);
        renderFlare(poseStack, buffers);
        renderRays(poseStack, buffers, age, seed);
        poseStack.popPose();
    }

    private static void renderFlare(PoseStack poseStack, MultiBufferSource buffers) {
        poseStack.pushPose();
        poseStack.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());

        VertexConsumer buffer = buffers.getBuffer(RenderType.entityTranslucentEmissive(FLARE_TEXTURE));
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();

        vertex(buffer, pose, normal, -FLARE_SIZE, -FLARE_SIZE, 0, 1);
        vertex(buffer, pose, normal, FLARE_SIZE, -FLARE_SIZE, 1, 1);
        vertex(buffer, pose, normal, FLARE_SIZE, FLARE_SIZE, 1, 0);
        vertex(buffer, pose, normal, -FLARE_SIZE, FLARE_SIZE, 0, 0);

        poseStack.popPose();
    }

    private static void vertex(VertexConsumer buffer, Matrix4f pose, Matrix3f normal, float x, float y, float u, float v) {
        buffer.vertex(pose, x, y, 0).color(255, 255, 255, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(normal, 0, 0, 1).endVertex();
    }

    private static void renderRays(PoseStack poseStack, MultiBufferSource buffers, float age, long seed) {
        Random random = new Random(seed);
        VertexConsumer buffer = buffers.getBuffer(RenderType.lightning());

        for (int j = 0; j < RAY_COUNT; j++) {
            int m = random.nextInt(10);
            int n = random.nextInt(10);
            float sliceAngle = 20 + m;

            poseStack.pushPose();
            poseStack.mulPose(Axis.XP.rotationDegrees(31 * m));
            poseStack.mulPose(Axis.ZP.rotationDegrees(31 * n));
            Matrix4f matrix = poseStack.last().pose();

            float x1 = RAY_LENGTH * Mth.sin((age + 40 * j) * Mth.DEG_TO_RAD);
            float z1 = RAY_LENGTH * Mth.cos((age + 40 * j) * Mth.DEG_TO_RAD);
            float x2 = RAY_LENGTH * Mth.sin((age + 40 * j - sliceAngle) * Mth.DEG_TO_RAD);
            float z2 = RAY_LENGTH * Mth.cos((age + 40 * j - sliceAngle) * Mth.DEG_TO_RAD);

            // Bright at the centre, fading out towards the tips
            buffer.vertex(matrix, 0, 0, 0).color(255, 255, 240, 160).endVertex();
            buffer.vertex(matrix, 0, 0, 0).color(255, 255, 240, 160).endVertex();
            buffer.vertex(matrix, x1, 0, z1).color(255, 255, 200, 0).endVertex();
            buffer.vertex(matrix, x2, 0, z2).color(255, 255, 200, 0).endVertex();

            poseStack.popPose();
        }
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
