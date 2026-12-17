package com.binaris.wizardry.core.mixin.client;

import com.binaris.wizardry.client.renderer.MinionPointerRenderer;
import com.binaris.wizardry.client.renderer.entity.layers.LayerDisintegrateAnimation;
import com.binaris.wizardry.client.renderer.entity.layers.LayerFrost;
import com.binaris.wizardry.client.renderer.entity.layers.LayerStone;
import com.binaris.wizardry.client.renderer.entity.layers.LayerSummonAnimation;
import com.binaris.wizardry.client.renderer.entity.layers.LayerWindWings;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/// Adds the summon appear/disappear overlay, disintegration, frost and stone layers to every living entity renderer, hides the
/// normal model while one of those animations is playing, and draws the minion command arrows. Players also get the
/// wind wings layer.
///
/// This is a common mixin loaded by both Fabric and Forge, so no per-loader registration is needed: minions and
/// disintegrated entities are arbitrary mobs, so the layers have to be present on every `LivingEntityRenderer` anyway.
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, M extends EntityModel<T>> {

    @Shadow
    protected List<RenderLayer<T, M>> layers;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void EBWIZARDRY$addSummonAnimationLayer(CallbackInfo ci) {
        RenderLayerParent<T, M> parent = (RenderLayerParent<T, M>) (Object) this;
        this.layers.add(new LayerSummonAnimation<T, M>(parent));
        this.layers.add(new LayerDisintegrateAnimation<T, M>(parent));
        this.layers.add(new LayerFrost<T, M>(parent));
        this.layers.add(new LayerStone<T, M>(parent));
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void EBWIZARDRY$addWindWingsLayer(EntityRendererProvider.Context context, M model, float shadowRadius, CallbackInfo ci) {
        if ((Object) this instanceof PlayerRenderer) {
            this.layers.add(new LayerWindWings<T, M>((RenderLayerParent<T, M>) (Object) this, context.getModelSet()));
        }
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("TAIL"))
    private void EBWIZARDRY$renderMinionPointers(T entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int packedLight, CallbackInfo ci) {
        MinionPointerRenderer.render(entity, poseStack, buffers);
    }

    @Inject(method = "getRenderType", at = @At("HEAD"), cancellable = true)
    private void EBWIZARDRY$hideModelDuringOverlayAnimation(LivingEntity entity, boolean bodyVisible, boolean invisibleToPlayer, boolean glowing, CallbackInfoReturnable<RenderType> cir) {
        if (LayerSummonAnimation.shouldHideModel(entity) || LayerDisintegrateAnimation.shouldHideModel(entity)) {
            cir.setReturnValue(null);
        }
    }
}
