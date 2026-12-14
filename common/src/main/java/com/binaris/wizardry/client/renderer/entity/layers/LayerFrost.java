package com.binaris.wizardry.client.renderer.entity.layers;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.content.effect.FrozenSolidMobEffect;
import com.binaris.wizardry.setup.registries.EBMobEffects;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/// Draws a frost texture over creatures with the frost effect or frozen solid. Port of the 1.12.2 `LayerFrost`.
public class LayerFrost<T extends LivingEntity, M extends EntityModel<T>> extends LayerTiledOverlay<T, M> {
    private static final ResourceLocation TEXTURE = WizardryMainMod.location("textures/entity/frost_overlay.png");

    public LayerFrost(RenderLayerParent<T, M> renderer) {
        super(renderer);
    }

    @Override
    public boolean shouldRender(T entity, float partialTicks) {
        if (entity.isInvisible()) return false;
        return entity.hasEffect(EBMobEffects.FROST.get()) || FrozenSolidMobEffect.isFrozen(entity);
    }

    @Override
    public ResourceLocation getTexture(T entity, float partialTicks) {
        return TEXTURE;
    }
}
