package com.binaris.wizardry.client.renderer.entity.layers;

import com.binaris.wizardry.content.effect.PetrifiedMobEffect;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/// Draws a stone texture over petrified creatures. Port of the 1.12.2 `LayerStone`.
public class LayerStone<T extends LivingEntity, M extends EntityModel<T>> extends LayerTiledOverlay<T, M> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/block/stone.png");

    public LayerStone(RenderLayerParent<T, M> renderer) {
        super(renderer);
    }

    @Override
    public boolean shouldRender(T entity, float partialTicks) {
        return !entity.isInvisible() && PetrifiedMobEffect.isPetrified(entity);
    }

    @Override
    public ResourceLocation getTexture(T entity, float partialTicks) {
        return TEXTURE;
    }
}
