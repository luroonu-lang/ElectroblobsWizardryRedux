package com.binaris.wizardry.client.renderer.entity.layers;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.client.model.IceGiantModel;
import com.binaris.wizardry.content.entity.living.IceGiant;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/// Makes the ice giant's eyes and the frost core in its chest glow, even in the dark.
public class IceGiantGlowLayer extends EyesLayer<IceGiant, IceGiantModel> {
    private static final RenderType GLOW = RenderType.eyes(new ResourceLocation(WizardryMainMod.MOD_ID, "textures/entity/ice_giant_glow.png"));

    public IceGiantGlowLayer(RenderLayerParent<IceGiant, IceGiantModel> parent) {
        super(parent);
    }

    @Override
    public @NotNull RenderType renderType() {
        return GLOW;
    }
}
