package com.binaris.wizardry.client.renderer.entity;

import com.binaris.wizardry.content.entity.living.Decoy;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;

/// Draws a decoy as a copy of its caster: player casters are drawn with their own skin (and the decoy's copy of their
/// equipment) using the decoy's own animation; any other caster is drawn with its own renderer at the decoy's position.
/// Generic so that decoy subclasses, such as the ice mirror, can use it too.
public class DecoyRenderer<T extends Decoy> extends LivingEntityRenderer<T, PlayerModel<T>> {
    private final PlayerModel<T> wideModel;
    private final PlayerModel<T> slimModel;

    public DecoyRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.wideModel = this.model;
        this.slimModel = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        this.addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
        this.addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
    }

    @Override
    public void render(@NotNull T decoy, float entityYaw, float partialTicks, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource buffer, int packedLight) {
        LivingEntity caster = decoy.getCaster();

        if (caster instanceof AbstractClientPlayer player) {
            this.model = "slim".equals(player.getModelName()) ? slimModel : wideModel;
            super.render(decoy, entityYaw, partialTicks, poseStack, buffer, packedLight);
        } else if (caster != null) {
            renderAsCaster(decoy, caster, entityYaw, partialTicks, poseStack, buffer, packedLight);
        }
    }

    /// Temporarily gives the caster the decoy's rotations and renders it with its own renderer at the decoy's position.
    private static void renderAsCaster(Decoy decoy, LivingEntity caster, float entityYaw, float partialTicks,
                                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float xRot = caster.getXRot(), xRotO = caster.xRotO;
        float bodyRot = caster.yBodyRot, bodyRotO = caster.yBodyRotO;
        float headRot = caster.yHeadRot, headRotO = caster.yHeadRotO;
        int hurtTime = caster.hurtTime;

        caster.setXRot(decoy.getXRot());
        caster.xRotO = decoy.xRotO;
        caster.yBodyRot = decoy.yBodyRot;
        caster.yBodyRotO = decoy.yBodyRotO;
        caster.yHeadRot = decoy.yHeadRot;
        caster.yHeadRotO = decoy.yHeadRotO;
        caster.hurtTime = decoy.hurtTime;

        EntityRenderer<? super LivingEntity> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(caster);
        renderer.render(caster, entityYaw, partialTicks, poseStack, buffer, packedLight);

        caster.setXRot(xRot);
        caster.xRotO = xRotO;
        caster.yBodyRot = bodyRot;
        caster.yBodyRotO = bodyRotO;
        caster.yHeadRot = headRot;
        caster.yHeadRotO = headRotO;
        caster.hurtTime = hurtTime;
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull T decoy) {
        if (decoy.getCaster() instanceof AbstractClientPlayer player) return player.getSkinTextureLocation();
        return DefaultPlayerSkin.getDefaultSkin(decoy.getUUID());
    }

    @Override
    protected void scale(@NotNull T decoy, @NotNull PoseStack poseStack, float partialTicks) {
        // Same scale as the player renderer
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
    }
}
