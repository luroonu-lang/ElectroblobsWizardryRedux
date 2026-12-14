package com.binaris.wizardry.client.renderer.entity;

import com.binaris.wizardry.client.renderer.FadingBufferSource;
import com.binaris.wizardry.content.entity.living.SpiritHorse;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HorseModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.AbstractHorseRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The 1.12 spirit horse texture uses the old (pre-1.14) horse UV layout, which doesn't fit the current horse model.
/// Instead, the vanilla white horse texture is drawn tinted pale blue and semi-transparent, matching the original look.
public class SpiritHorseRenderer extends AbstractHorseRenderer<SpiritHorse, HorseModel<SpiritHorse>> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/horse/horse_white.png");
    private static final float RED = 0.62f, GREEN = 0.67f, BLUE = 0.9f, ALPHA = 0.45f;

    public SpiritHorseRenderer(EntityRendererProvider.Context context) {
        super(context, new HorseModel<>(context.bakeLayer(ModelLayers.HORSE)), 1.1F);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull SpiritHorse entity) {
        return TEXTURE;
    }

    @Override
    protected @Nullable RenderType getRenderType(@NotNull SpiritHorse entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        if (bodyVisible || translucent) return RenderType.entityTranslucent(getTextureLocation(entity));
        return super.getRenderType(entity, false, false, glowing);
    }

    @Override
    public void render(@NotNull SpiritHorse entity, float entityYaw, float partialTicks, @NotNull PoseStack poseStack,
                       @NotNull MultiBufferSource buffer, int packedLight) {
        MultiBufferSource tinted = FadingBufferSource.wrap(buffer, RED, GREEN, BLUE, ALPHA * entity.getOpacity());
        super.render(entity, entityYaw, partialTicks, poseStack, tinted, packedLight);
    }
}
