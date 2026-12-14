package com.binaris.wizardry.client.renderer.entity;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.api.client.util.ClientUtils;
import com.binaris.wizardry.content.entity.construct.BlackHoleConstruct;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/// Ported from the 1.12.2 `RenderBlackHole`: 30 rotating triangular rays fanning out from the centre, plus a
/// camera-facing centre quad. Both are full-bright and translucent (the translucent buffer sorts the rays for us).
public class BlackHoleRenderer extends EntityRenderer<BlackHoleConstruct> {
    private static final ResourceLocation RAY_TEXTURE = WizardryMainMod.location("textures/entity/black_hole/ray.png");
    private static final ResourceLocation CENTRE_TEXTURE = WizardryMainMod.location("textures/entity/black_hole/centre.png");
    private static final float DEG = Mth.PI / 180f;

    public BlackHoleRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(@NotNull BlackHoleConstruct entity, float entityYaw, float partialTicks, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();

        float s = ClientUtils.smoothScaleFactor(entity.lifetime, entity.tickCount, partialTicks, 10, 10);
        poseStack.scale(s, s, s);

        int light = LightTexture.FULL_BRIGHT;
        VertexConsumer rays = buffer.getBuffer(RenderType.entityTranslucent(RAY_TEXTURE));
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        float radius = 3.0f * entity.getSizeMultiplier();
        float time = entity.tickCount + partialTicks;

        for (int j = 0; j < entity.randomiser.length; j++) {
            int a = entity.randomiser[j];
            int b = entity.randomiser2[j];
            int sliceAngle = 20 + a;

            float x1 = radius * Mth.sin((time + 40 * j) * DEG);
            float z1 = radius * Mth.cos((time + 40 * j) * DEG);
            float x2 = radius * Mth.sin((time + 40 * j - sliceAngle) * DEG);
            float z2 = radius * Mth.cos((time + 40 * j - sliceAngle) * DEG);

            // Tilts each ray's circle by a pseudo-random angle (same maths as the original)
            float ax1 = x1 * Mth.cos(31 * b);
            float ay1 = z1 * Mth.sin(31 * a) + x1 * Mth.cos(31 * a) * Mth.sin(31 * b);
            float az1 = z1 * Mth.cos(31 * a);
            float ax2 = x2 * Mth.cos(31 * b);
            float ay2 = z2 * Mth.sin(31 * a) + x2 * Mth.cos(31 * a) * Mth.sin(31 * b);
            float az2 = z2 * Mth.cos(31 * a);

            // A triangle drawn as a quad with two vertices at the centre
            vertex(rays, pose, normal, 0, 0, 0, 0, 0, light);
            vertex(rays, pose, normal, 0, 0, 0, 0, 1, light);
            vertex(rays, pose, normal, ax2, ay2, az2, 1, 1, light);
            vertex(rays, pose, normal, ax1, ay1, az1, 1, 0, light);
        }

        // Camera-facing centre
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        VertexConsumer centre = buffer.getBuffer(RenderType.entityTranslucent(CENTRE_TEXTURE));
        pose = poseStack.last().pose();
        normal = poseStack.last().normal();
        vertex(centre, pose, normal, -0.4f, 0.4f, 0, 0, 0, light);
        vertex(centre, pose, normal, 0.4f, 0.4f, 0, 1, 0, light);
        vertex(centre, pose, normal, 0.4f, -0.4f, 0, 1, 1, light);
        vertex(centre, pose, normal, -0.4f, -0.4f, 0, 0, 1, light);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f pose, Matrix3f normal, float x, float y, float z,
                               float u, float v, int light) {
        consumer.vertex(pose, x, y, z).color(255, 255, 255, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light).normal(normal, 0, 1, 0).endVertex();
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull BlackHoleConstruct entity) {
        return RAY_TEXTURE;
    }
}
