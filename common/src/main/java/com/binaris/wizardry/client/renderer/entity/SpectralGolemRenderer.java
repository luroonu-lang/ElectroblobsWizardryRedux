package com.binaris.wizardry.client.renderer.entity;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.client.renderer.FadingBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.IronGolemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.IronGolem;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Iron golem model with the spectral golem texture, drawn at 70% opacity like the 1.12 renderer.
public class SpectralGolemRenderer extends IronGolemRenderer {
    private static final ResourceLocation TEXTURE = WizardryMainMod.location("textures/entity/spectral_golem.png");
    private static final float OPACITY = 0.7f;

    public SpectralGolemRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull IronGolem entity) {
        return TEXTURE;
    }

    @Override
    protected @Nullable RenderType getRenderType(@NotNull IronGolem entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        if (bodyVisible || translucent) return RenderType.entityTranslucent(getTextureLocation(entity));
        return super.getRenderType(entity, false, false, glowing);
    }

    @Override
    public void render(@NotNull IronGolem entity, float entityYaw, float partialTicks, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTicks, poseStack, FadingBufferSource.wrap(buffer, OPACITY), packedLight);
    }
}
