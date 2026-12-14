package com.binaris.wizardry.client.renderer.entity;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.client.model.PhoenixModel;
import com.binaris.wizardry.content.entity.living.Phoenix;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Full-bright, translucent phoenix (the 1.12 renderer disabled lighting and enabled blending).
public class PhoenixRenderer extends MobRenderer<Phoenix, PhoenixModel> {
    private static final ResourceLocation TEXTURE = WizardryMainMod.location("textures/entity/phoenix.png");

    public PhoenixRenderer(EntityRendererProvider.Context context) {
        super(context, new PhoenixModel(context.bakeLayer(PhoenixModel.LAYER_LOCATION)), 1.0F);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull Phoenix entity) {
        return TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(@NotNull Phoenix entity, @NotNull BlockPos pos) {
        return 15;
    }

    @Override
    protected @Nullable RenderType getRenderType(@NotNull Phoenix entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        if (bodyVisible || translucent) return RenderType.entityTranslucent(getTextureLocation(entity));
        return super.getRenderType(entity, false, false, glowing);
    }

    @Override
    protected void setupRotations(@NotNull Phoenix entity, @NotNull PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTicks) {
        poseStack.translate(0.0F, -0.1F, 0.0F);
        super.setupRotations(entity, poseStack, ageInTicks, rotationYaw, partialTicks);
    }
}
