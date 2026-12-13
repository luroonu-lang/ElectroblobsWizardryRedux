package com.binaris.wizardry.client.renderer.entity;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.api.client.util.ClientUtils;
import com.binaris.wizardry.content.entity.construct.RadiantTotemConstruct;
import com.binaris.wizardry.content.entity.construct.TotemConstruct;
import com.binaris.wizardry.content.entity.construct.WitheringTotemConstruct;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/// Draws a totem as in 1.12: a camera-facing coloured flare behind a small tumbling cube whose texture cycles every
/// tick. It scales in and out with the totem's lifetime.
///
/// 1.12 tinted the flare with additive texture blending (GL_ADD), which shaders don't do; the flare is drawn with
/// [RenderType#eyes(ResourceLocation)] instead, which adds the tinted texture to what is behind it, so the glow keeps
/// its colour but the darker edge of the texture doesn't show.
public abstract class TotemRenderer<T extends TotemConstruct> extends EntityRenderer<T> {
    private static final ResourceLocation FLARE_TEXTURE = WizardryMainMod.location("textures/entity/totem/flare.png");
    private static final ResourceLocation[] CUBE_TEXTURES = new ResourceLocation[14];

    static {
        for (int i = 0; i < CUBE_TEXTURES.length; i++) {
            CUBE_TEXTURES[i] = WizardryMainMod.location("textures/entity/totem/cube_" + i + ".png");
        }
    }

    protected TotemRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /// The flare colour as 0xRRGGBB.
    protected abstract int getFlareColour(T entity);

    /// Extra scale on top of the lifetime scaling.
    protected float getExtraScale(T entity) {
        return 1;
    }

    @Override
    public void render(@NotNull T entity, float yaw, float partialTicks, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0, entity.getBbHeight() / 2, 0);

        float s = ClientUtils.smoothScaleFactor(entity.lifetime, entity.tickCount, partialTicks, 10, 10) * getExtraScale(entity);
        poseStack.scale(s, s, s);

        drawFlare(getFlareColour(entity), poseStack, buffers);
        drawCube(entity, partialTicks, poseStack, buffers);

        poseStack.popPose();
        super.render(entity, yaw, partialTicks, poseStack, buffers, packedLight);
    }

    private void drawFlare(int colour, PoseStack poseStack, MultiBufferSource buffers) {
        poseStack.pushPose();
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        poseStack.mulPose(Axis.YP.rotationDegrees(180));

        int r = colour >> 16 & 255, g = colour >> 8 & 255, b = colour & 255;
        VertexConsumer buffer = buffers.getBuffer(RenderType.eyes(FLARE_TEXTURE));
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        float rad = 0.5f;

        vertex(buffer, pose, normal, -rad, rad, 0, 0, 0, r, g, b);
        vertex(buffer, pose, normal, rad, rad, 0, 1, 0, r, g, b);
        vertex(buffer, pose, normal, rad, -rad, 0, 1, 1, r, g, b);
        vertex(buffer, pose, normal, -rad, -rad, 0, 0, 1, r, g, b);

        poseStack.popPose();
    }

    private void drawCube(T entity, float partialTicks, PoseStack poseStack, MultiBufferSource buffers) {
        poseStack.pushPose();

        float age = entity.tickCount + partialTicks;
        float rotationSpeed = 2;

        poseStack.mulPose(Axis.YP.rotationDegrees(age * rotationSpeed / 2));
        poseStack.mulPose(Axis.of(new Vector3f(0.7071f, 0, 0.7071f)).rotationDegrees(60));
        poseStack.mulPose(Axis.YP.rotationDegrees(age * rotationSpeed));
        poseStack.scale(0.5f, 0.5f, 0.5f);

        VertexConsumer buffer = buffers.getBuffer(RenderType.entityTranslucent(CUBE_TEXTURES[entity.tickCount % CUBE_TEXTURES.length]));
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        float h = 0.5f;

        // Same UV regions as 1.12; the render type doesn't cull, so winding doesn't matter
        face(buffer, pose, normal, -h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h, 0.5f, 0, 0.75f, 0.5f); // Bottom
        face(buffer, pose, normal, -h, h, -h, h, h, -h, h, h, h, -h, h, h, 0.25f, 0, 0.5f, 0.5f); // Top
        face(buffer, pose, normal, -h, h, h, h, h, h, h, -h, h, -h, -h, h, 0.75f, 0.5f, 1, 1); // South
        face(buffer, pose, normal, h, h, h, h, h, -h, h, -h, -h, h, -h, h, 0, 0.5f, 0.25f, 1); // East
        face(buffer, pose, normal, h, h, -h, -h, h, -h, -h, -h, -h, h, -h, -h, 0.25f, 0.5f, 0.5f, 1); // North
        face(buffer, pose, normal, -h, h, -h, -h, h, h, -h, -h, h, -h, -h, -h, 0.5f, 0.5f, 0.75f, 1); // West

        poseStack.popPose();
    }

    private static void face(VertexConsumer buffer, Matrix4f pose, Matrix3f normal,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4,
                             float u1, float v1, float u2, float v2) {
        vertex(buffer, pose, normal, x1, y1, z1, u1, v1, 255, 255, 255);
        vertex(buffer, pose, normal, x2, y2, z2, u2, v1, 255, 255, 255);
        vertex(buffer, pose, normal, x3, y3, z3, u2, v2, 255, 255, 255);
        vertex(buffer, pose, normal, x4, y4, z4, u1, v2, 255, 255, 255);
    }

    private static void vertex(VertexConsumer buffer, Matrix4f pose, Matrix3f normal, float x, float y, float z,
                               float u, float v, int r, int g, int b) {
        buffer.vertex(pose, x, y, z).color(r, g, b, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(normal, 0, 1, 0).endVertex();
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull T entity) {
        return CUBE_TEXTURES[entity.tickCount % CUBE_TEXTURES.length];
    }

    public static class Withering extends TotemRenderer<WitheringTotemConstruct> {
        public Withering(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        protected int getFlareColour(WitheringTotemConstruct entity) {
            // Gets redder the more health it drains
            return ClientUtils.mixColor(0xb333e6, 0xff0044, entity.getHealthDrained() / 50f);
        }

        @Override
        protected float getExtraScale(WitheringTotemConstruct entity) {
            // And bigger
            return 1 + entity.getHealthDrained() / 50f * 0.3f;
        }
    }

    public static class Radiant extends TotemRenderer<RadiantTotemConstruct> {
        public Radiant(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        protected int getFlareColour(RadiantTotemConstruct entity) {
            return 0xfff49b; // (1, 0.957, 0.608)
        }
    }
}
