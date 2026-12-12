package com.binaris.wizardry.content.spell.necromancy;

import com.binaris.wizardry.api.content.event.EBLivingHurtEvent;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.Spells;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/// While channelled, attacks against the caster are partly reflected back at the attacker: the caster takes
/// `1 - reflected_fraction` of the damage as magic damage, and the attacker takes the rest.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class ShadowWard extends Spell {
    public static final SpellProperty<Float> REFLECTED_FRACTION = SpellProperty.floatProperty("reflected_fraction", 0.5F);

    /// Set while the ward is dealing damage, so damage it causes is never reflected again (for example between two
    /// warded entities). In the original this was done with "retaliatory" damage sources.
    private static boolean reflecting = false;

    public ShadowWard() {
        this.soundValues(0.6f, 1, 0);
    }

    @Override
    public boolean isInstantCast() {
        return false;
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        Player caster = ctx.caster();
        Level world = ctx.world();

        if (world.isClientSide) {
            double dx = -1 + 2 * world.random.nextFloat();
            double dy = -1 + world.random.nextFloat();
            double dz = -1 + 2 * world.random.nextFloat();
            world.addParticle(ParticleTypes.PORTAL, caster.getX(), caster.getY() + caster.getEyeHeight(), caster.getZ(), dx, dy, dz);
        }

        this.playSound(world, caster, ctx.castingTicks(), -1);
        return true;
    }

    public static void onLivingHurt(EBLivingHurtEvent event) {
        if (event.isCanceled() || reflecting) return;

        LivingEntity entity = event.getDamagedEntity();
        DamageSource source = event.getSource();

        if (!(source.getEntity() instanceof LivingEntity attacker)) return;
        if (!EntityUtil.isCasting(entity, Spells.SHADOW_WARD)) return;
        // Damage that ignores armour (starvation, magic...) can't be warded, same as "unblockable" damage in 1.12
        if (source.is(DamageTypeTags.BYPASSES_ARMOR)) return;

        event.setCanceled(true);

        float reflectedFraction = Mth.clamp(Spells.SHADOW_WARD.property(REFLECTED_FRACTION), 0, 1);
        float amount = event.getAmount();

        reflecting = true;
        try {
            entity.hurt(entity.damageSources().magic(), amount * (1 - reflectedFraction));
            attacker.hurt(MagicDamageSource.causeDirectMagicDamage(entity, EBDamageSources.SORCERY), amount * reflectedFraction);
        } finally {
            reflecting = false;
        }
    }

    @Override
    protected void playSound(Level world, LivingEntity entity, int castTicks, int duration) {
        this.playSoundLoop(world, entity, castTicks);
    }

    @Override
    protected void playSound(Level world, double x, double y, double z, int ticksInUse, int duration) {
        this.playSoundLoop(world, x, y, z, ticksInUse, duration);
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.NECROMANCY, SpellTypes.DEFENCE, SpellAction.BLOCK, 10, 0, 0)
                .add(REFLECTED_FRACTION, 0.5F)
                .build();
    }
}
