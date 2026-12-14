package com.binaris.wizardry.client.renderer.entity;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.client.renderer.FadingBufferSource;
import com.binaris.wizardry.content.entity.living.SpiritWolf;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.WolfRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Wolf;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Vanilla wolf model with the (semi-transparent) spirit wolf texture, fading out while the wolf is being dismissed.
public class SpiritWolfRenderer extends WolfRenderer {
    private static final ResourceLocation TEXTURE = WizardryMainMod.location("textures/entity/spirit_wolf.png");

    public SpiritWolfRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull Wolf entity) {
        return TEXTURE;
    }

    @Override
    protected @Nullable RenderType getRenderType(@NotNull Wolf entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        if (bodyVisible || translucent) return RenderType.entityTranslucent(getTextureLocation(entity));
        return super.getRenderType(entity, false, false, glowing);
    }

    @Override
    public void render(@NotNull Wolf entity, float entityYaw, float partialTicks, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource buffer, int packedLight) {
        float opacity = entity instanceof SpiritWolf wolf ? wolf.getOpacity() : 1;
        super.render(entity, entityYaw, partialTicks, poseStack, FadingBufferSource.wrap(buffer, opacity), packedLight);
    }
}
