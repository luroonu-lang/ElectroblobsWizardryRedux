package com.binaris.wizardry.client.particle;

import com.binaris.wizardry.api.client.particle.ParticleTargeted;
import com.binaris.wizardry.api.client.particle.ParticleWizardry;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/// A magical vine stretched between two points, decorated with leaves. Used by the grapple spell.
///
/// The sprite set (see `particles/vine.json`) holds the stem texture first, followed by the [#LEAF_TEXTURE_COUNT] leaf
/// textures. The stem is drawn as a chain of thin boxes so the texture tiles along the vine, and everything is drawn
/// back-to-front so it looks like the vine is growing from the origin rather than the endpoint.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class ParticleVine extends ParticleTargeted {
    /// Half the width of the vine.
    private static final float THICKNESS = 0.02f;
    private static final float LEAF_SPACING = 0.5f;
    private static final float SEGMENT_LENGTH = 1;
    private static final int LEAF_TEXTURE_COUNT = 5;
    private static final float LEAF_COLOUR_VARIATION = 0.3f;

    private final SpriteSet sprites;

    public ParticleVine(ClientLevel world, double x, double y, double z, SpriteSet spriteProvider) {
        super(world, x, y, z, spriteProvider, false);
        this.sprites = spriteProvider;
        this.setLifetime(0);
        this.quadSize = 1;
        this.setColor(0.2f, 0.65f, 0f);
    }

    @Override
    public @NotNull ParticleRenderType getRenderType() {
        return ParticleRenderType.CUSTOM;
    }

    @Override
    protected boolean shouldApplyOriginOffset() {
        return false;
    }

    /// Index 0 of the sprite set is the stem, indices 1 to [#LEAF_TEXTURE_COUNT] are the leaves.
    private TextureAtlasSprite sprite(int index) {
        return sprites.get(index, LEAF_TEXTURE_COUNT);
    }

    @Override
    protected void draw(PoseStack stack, Tesselator tesselator, float length, float tickDelta) {
        // Reset the random so we get the same sequence of numbers each frame
        random.setSeed(seed);

        float scale = this.quadSize;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);

        BufferBuilder buffer = tesselator.getBuilder();
        TextureAtlasSprite stem = sprite(0);

        // The stem texture can't be tiled in texture space because it's on a sprite sheet, so draw lots of boxes
        int i = 0;
        while (i + SEGMENT_LENGTH < length) {
            drawShearedBox(stack, buffer, stem, length - i, length - i - SEGMENT_LENGTH, THICKNESS * scale);
            i += SEGMENT_LENGTH;
        }
        drawShearedBox(stack, buffer, stem, length - i, 0, THICKNESS * scale);

        float w = 16 * THICKNESS * scale;

        for (float l = length; l > 0; l -= LEAF_SPACING) {
            stack.pushPose();
            stack.mulPose(Axis.ZP.rotationDegrees(random.nextInt(4) * 90));

            TextureAtlasSprite leaf = sprite(1 + random.nextInt(LEAF_TEXTURE_COUNT));
            float u1 = leaf.getU0(), u2 = leaf.getU1();
            float v1 = leaf.getV0(), v2 = leaf.getV1();

            float r = Mth.clamp(rCol + (random.nextFloat() - 0.5f) * LEAF_COLOUR_VARIATION, 0, 1);
            float g = Mth.clamp(gCol + (random.nextFloat() - 0.5f) * LEAF_COLOUR_VARIATION, 0, 1);
            float b = Mth.clamp(bCol + (random.nextFloat() - 0.5f) * LEAF_COLOUR_VARIATION, 0, 1);

            Matrix4f pose = stack.last().pose();
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            buffer.vertex(pose, 0, 0, l).uv(u1, v1).color(r, g, b, alpha).endVertex();
            buffer.vertex(pose, w, 0, l).uv(u2, v1).color(r, g, b, alpha).endVertex();
            buffer.vertex(pose, w, w, l).uv(u2, v2).color(r, g, b, alpha).endVertex();
            buffer.vertex(pose, 0, w, l).uv(u1, v2).color(r, g, b, alpha).endVertex();
            BufferUploader.drawWithShader(buffer.end());

            stack.popPose();
        }

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    /// Draws one segment of the stem along the z-axis, from z1 to z2, with the given half-width.
    private void drawShearedBox(PoseStack stack, BufferBuilder buffer, TextureAtlasSprite stem, float z1, float z2, float width) {
        float u1 = stem.getU0();
        float u2 = u1 + (stem.getU1() - u1) * (z1 - z2) / SEGMENT_LENGTH;
        float v1 = stem.getV0();
        float dv = stem.getV1() - v1;
        // width * 8 gives the total 'circumference' of the box
        float v2 = v1 + dv * 0.0625f;
        float v3 = v1 + dv * 0.125f;
        float v4 = v1 + dv * 0.1875f;
        float v5 = v1 + dv * 0.25f;

        Matrix4f pose = stack.last().pose();
        float r = rCol, g = gCol, b = bCol, a = alpha;

        buffer.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.vertex(pose, -width, -width, z1).uv(u1, v1).color(r, g, b, a).endVertex();
        buffer.vertex(pose, -width, -width, z2).uv(u2, v1).color(r, g, b, a).endVertex();
        buffer.vertex(pose, -width, width, z1).uv(u1, v2).color(r, g, b, a).endVertex();
        buffer.vertex(pose, -width, width, z2).uv(u2, v2).color(r, g, b, a).endVertex();
        buffer.vertex(pose, width, width, z1).uv(u1, v3).color(r, g, b, a).endVertex();
        buffer.vertex(pose, width, width, z2).uv(u2, v3).color(r, g, b, a).endVertex();
        buffer.vertex(pose, width, -width, z1).uv(u1, v4).color(r, g, b, a).endVertex();
        buffer.vertex(pose, width, -width, z2).uv(u2, v4).color(r, g, b, a).endVertex();
        buffer.vertex(pose, -width, -width, z1).uv(u1, v5).color(r, g, b, a).endVertex();
        buffer.vertex(pose, -width, -width, z2).uv(u2, v5).color(r, g, b, a).endVertex();
        BufferUploader.drawWithShader(buffer.end());
    }

    public static class VineProvider implements ParticleProvider<SimpleParticleType> {
        static SpriteSet spriteProvider;

        public VineProvider(SpriteSet sprite) {
            spriteProvider = sprite;
        }

        public static ParticleWizardry createParticle(ClientLevel clientWorld, Vec3 vec3d) {
            return new ParticleVine(clientWorld, vec3d.x, vec3d.y, vec3d.z, spriteProvider);
        }

        @Nullable
        @Override
        public Particle createParticle(@NotNull SimpleParticleType parameters, @NotNull ClientLevel world, double x, double y, double z, double velocityX, double velocityY, double velocityZ) {
            return new ParticleVine(world, x, y, z, spriteProvider);
        }
    }
}
