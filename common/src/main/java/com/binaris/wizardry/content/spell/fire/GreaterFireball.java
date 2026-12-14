package com.binaris.wizardry.content.spell.fire;

import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.entity.projectile.LargeMagicFireballEntity;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.ProjectileSpell;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import org.jetbrains.annotations.NotNull;

/// Shoots a [LargeMagicFireballEntity], which explodes on impact. The blast modifier scales the explosion.
public class GreaterFireball extends ProjectileSpell<LargeMagicFireballEntity> {

    public GreaterFireball() {
        super(LargeMagicFireballEntity::new);
    }

    @Override
    protected void addProjectileExtras(CastContext ctx, LargeMagicFireballEntity projectile) {
        projectile.blastMultiplier = ctx.modifiers().getFactor(SpellModifiers.BLAST);
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.FIRE, SpellTypes.PROJECTILE, SpellAction.POINT, 20, 5, 30)
                .add(DefaultProperties.RANGE, 20f)
                .add(DefaultProperties.DAMAGE, 6f)
                .add(LargeMagicFireballEntity.EXPLOSION_POWER)
                .build();
    }
}
