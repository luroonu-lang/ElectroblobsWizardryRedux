package com.binaris.wizardry.client.renderer.entity;

import com.binaris.wizardry.content.entity.construct.ForcefieldConstruct;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;

/// Draws the forcefield as two nested UV spheres, like 1.12: an inner one seen from the inside and an outer one seen
/// from the outside, both pulsing slightly. It grows in when it appears and expands and fades out at the end.
///
/// 1.12 used plain alpha blending; this uses [RenderType#lightning()], the only untextured translucent type with
/// culling that 1.20.1 exposes, so the sphere looks a bit brighter (additive) than the original.
public class ForcefieldRenderer extends EntityRenderer<ForcefieldConstruct> {
    private static final float EXPANSION_TIME = 3;
    private static final int LAT_STEPS = 20;
    private static final int LONG_STEPS = 40;

    public ForcefieldRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(@NotNull ForcefieldConstruct entity, float yaw, float partialTicks, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource buffers, int packedLight) {
        float age = entity.tickCount + partialTicks;
        float pulse = Mth.sin(age / 10f);

        float r = 0.35f, g = 0.55f + 0.05f * pulse, b = 1;
        float radius = entity.getRadius();
        float a = 0.5f;

        int lifetime = entity.getLifetime();
        if (lifetime > 0 && age > lifetime - EXPANSION_TIME) {
            float f = (age - (lifetime - EXPANSION_TIME)) / EXPANSION_TIME;
            radius *= 1 + 0.2f * f;
            a *= Math.max(0, 1 - f);
        } else if (age < EXPANSION_TIME) {
            float f = 1 - (EXPANSION_TIME - age) / EXPANSION_TIME;
            radius *= f;
            a *= f;
        }

        if (radius <= 0 || a <= 0) return;

        VertexConsumer buffer = buffers.getBuffer(RenderType.lightning());
        Matrix4f pose = poseStack.last().pose();

        float inner = radius - 0.1f - 0.025f * pulse;
        // Inside first, as in 1.12
        drawSphere(buffer, pose, inner, true, r, g, b, a);
        drawSphere(buffer, pose, inner, false, 1, 1, 1, a * 0.4f);
        drawSphere(buffer, pose, radius, false, r, g, b, 0.7f * a);
    }

    /// Draws a lat/long sphere as quads. With culling on, `inside` picks which side of the surface is visible.
    private static void drawSphere(VertexConsumer buffer, Matrix4f pose, float radius, boolean inside, float r, float g, float b, float a) {
        float latStep = Mth.PI / LAT_STEPS;
        float longStep = 2 * Mth.PI / LONG_STEPS;

        for (int i = 0; i < LAT_STEPS; i++) {
            float lat0 = -Mth.HALF_PI + i * latStep;
            float lat1 = lat0 + latStep;

            for (int j = 0; j < LONG_STEPS; j++) {
                float lon0 = -Mth.PI + j * longStep;
                float lon1 = lon0 + longStep;

                // Counter-clockwise seen from outside: (lat0, lon0), (lat0, lon1), (lat1, lon1), (lat1, lon0)
                if (inside) {
                    vertex(buffer, pose, radius, lat0, lon0, r, g, b, a);
                    vertex(buffer, pose, radius, lat1, lon0, r, g, b, a);
                    vertex(buffer, pose, radius, lat1, lon1, r, g, b, a);
                    vertex(buffer, pose, radius, lat0, lon1, r, g, b, a);
                } else {
                    vertex(buffer, pose, radius, lat0, lon0, r, g, b, a);
                    vertex(buffer, pose, radius, lat0, lon1, r, g, b, a);
                    vertex(buffer, pose, radius, lat1, lon1, r, g, b, a);
                    vertex(buffer, pose, radius, lat1, lon0, r, g, b, a);
                }
            }
        }
    }

    private static void vertex(VertexConsumer buffer, Matrix4f pose, float radius, float lat, float lon, float r, float g, float b, float a) {
        float h = radius * Mth.cos(lat);
        buffer.vertex(pose, h * Mth.sin(lon), radius * Mth.sin(lat), h * Mth.cos(lon)).color(r, g, b, a).endVertex();
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull ForcefieldConstruct entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
