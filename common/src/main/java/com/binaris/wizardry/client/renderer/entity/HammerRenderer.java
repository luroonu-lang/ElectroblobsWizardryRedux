package com.binaris.wizardry.client.renderer.entity;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.client.model.HammerModel;
import com.binaris.wizardry.content.entity.construct.HammerConstruct;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

/// Renders the lightning hammer upside down (head first), turned by its yaw and spun by its pitch, as in 1.12.
public class HammerRenderer extends EntityRenderer<HammerConstruct> {
    private static final ResourceLocation TEXTURE = WizardryMainMod.location("textures/entity/lightning_hammer.png");
    private final HammerModel model;

    public HammerRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new HammerModel(context.bakeLayer(HammerModel.LAYER_LOCATION));
    }

    @Override
    public void render(@NotNull HammerConstruct entity, float yaw, float partialTicks, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0, 1.5, 0);
        poseStack.mulPose(Axis.ZP.rotationDegrees(180));
        poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTicks, entity.yRotO, entity.getYRot())));
        poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTicks, entity.xRotO, entity.getXRot()) + entity.getSpinAngle(partialTicks)));
        // Same transform as 1.12: ModelPart draws in 1/16 block units with no flip, so the 180 degree turn puts the head at the bottom
        model.renderToBuffer(poseStack, buffers.getBuffer(model.renderType(TEXTURE)), packedLight, OverlayTexture.NO_OVERLAY,
                1, 1, 1, 1);
        poseStack.popPose();
        super.render(entity, yaw, partialTicks, poseStack, buffers, packedLight);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull HammerConstruct entity) {
        return TEXTURE;
    }
}
