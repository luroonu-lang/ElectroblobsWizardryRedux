package com.binaris.wizardry.client.renderer.entity;

import com.binaris.wizardry.api.client.util.ClientUtils;
import com.binaris.wizardry.content.entity.construct.MagicLightConstruct;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import static com.binaris.wizardry.client.renderer.blockentity.MagicLightRenderer.FLARE_TEXTURE;
import static com.binaris.wizardry.client.renderer.blockentity.MagicLightRenderer.renderLight;

/// Draws the magic light that follows its caster, which looks just like the one that stays in place.
public class MagicLightRenderer extends EntityRenderer<MagicLightConstruct> {
    public MagicLightRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(@NotNull MagicLightConstruct light, float yaw, float partialTick, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0, light.getBbHeight() / 2, 0);
        float scale = ClientUtils.smoothScaleFactor(light.lifetime, light.tickCount, partialTick, 10, 10);
        renderLight(poseStack, buffers, light.tickCount + partialTick, scale, light.getId());
        poseStack.popPose();
        super.render(light, yaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull MagicLightConstruct light) {
        return FLARE_TEXTURE;
    }
}
