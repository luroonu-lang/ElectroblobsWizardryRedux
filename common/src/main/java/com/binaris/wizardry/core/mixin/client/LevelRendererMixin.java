package com.binaris.wizardry.core.mixin.client;

import com.binaris.wizardry.client.effect.SixthSenseHighlighter;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    /// Colours the outline of creatures highlighted by sixth sense. Optional: if another mod changes this call, the
    /// outline just stays white.
    @Redirect(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getTeamColor()I"), require = 0)
    private int EBWIZARDRY$sixthSenseOutlineColour(Entity entity) {
        return SixthSenseHighlighter.getOutlineColour(entity, entity.getTeamColor());
    }
}
