package com.binaris.wizardry.content.item.artifact;

import com.binaris.wizardry.api.content.event.SpellCastEvent;
import com.binaris.wizardry.api.content.item.ICastItem;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.core.ArtifactEffectContext;
import com.binaris.wizardry.core.IArtifactEffect;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SwordItem;

public class BattlemageRingEffect implements IArtifactEffect {
    @Override
    public void onSpellPreCast(SpellCastEvent.Pre e, ArtifactEffectContext context) {
        if (e.getCaster() instanceof Player p && p.getOffhandItem().getItem() instanceof ICastItem && p.getMainHandItem().getItem() instanceof SwordItem) {
            e.getModifiers().multiply(SpellModifiers.POTENCY, 1.1f);
        }
    }
}
