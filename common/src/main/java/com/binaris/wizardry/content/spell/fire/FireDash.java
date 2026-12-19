package com.binaris.wizardry.content.spell.fire;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.data.ISpellVar;
import com.binaris.wizardry.api.content.data.SpellManagerData;
import com.binaris.wizardry.api.content.data.SpellVar;
import com.binaris.wizardry.api.content.data.VarPersistence;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.api.content.util.MagicDamageSource;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.AllyDesignation;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.EBDamageSources;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// The caster dashes forwards along the ground for [DefaultProperties#DURATION] ticks, wreathed in flames. Creatures
/// they pass through take [DefaultProperties#DAMAGE] (fire damage, so fire-immune ones don't) and are set on fire for
/// [DefaultProperties#EFFECT_DURATION] seconds. Hurting them every tick only lands once per dash, since creatures are
/// briefly immune after being hurt.
///
/// It doesn't place fire blocks, so it can't burn down buildings or forests by accident. The dash is horizontal only, so
/// it can't be used to fly, and it doesn't reset the fall distance.
public class FireDash extends Spell {
    /// Horizontal speed of the dash, in blocks per tick.
    public static final SpellProperty<Float> DASH_SPEED = SpellProperty.floatProperty("dash_speed", 1.0F);
    public static final ISpellVar<Integer> DASH_TIME = new SpellVar<Integer>(VarPersistence.NEVER).withTicker(FireDash::update);
    private static final ISpellVar<Float> DASH_POTENCY = new SpellVar<>(VarPersistence.NEVER);

    private static Integer update(Player player, Integer time) {
        if (time == null || time <= 0) return 0;
        if (player.isInWater()) return 0; // Doused

        Vec3 look = player.getLookAngle();
        Vec3 horizontal = new Vec3(look.x, 0, look.z);
        if (horizontal.lengthSqr() > 1.0E-4) {
            horizontal = horizontal.normalize().scale(Spells.FIRE_DASH.property(DASH_SPEED));
            player.setDeltaMovement(horizontal.x, Math.min(player.getDeltaMovement().y, 0), horizontal.z);
        }

        if (player.level().isClientSide) {
            for (int i = 0; i < 4; i++) {
                ParticleBuilder.create(EBParticles.MAGIC_FIRE, player.level().random, player.getX(), player.getY() + 0.3,
                        player.getZ(), 0.4).time(15).spawn(player.level());
            }
            return time - 1;
        }

        Float potency = Services.OBJECT_DATA.getSpellManagerData(player).getVariable(DASH_POTENCY);
        float damage = Spells.FIRE_DASH.property(DefaultProperties.DAMAGE) * (potency == null ? 1 : potency);
        int burnSeconds = Spells.FIRE_DASH.property(DefaultProperties.EFFECT_DURATION);

        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(0.75))) {
            if (target == player || !AllyDesignation.isValidTarget(player, target)) continue;
            if (target.hurt(MagicDamageSource.causeDirectMagicDamage(player, EBDamageSources.FIRE), damage)) {
                target.setSecondsOnFire(burnSeconds);
            }
        }
        player.hurtMarked = true;
        return time - 1;
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        Player caster = ctx.caster();
        if (caster.isInWater() || caster.isPassenger()) return false;

        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(caster);
        data.setVariable(DASH_TIME, property(DefaultProperties.DURATION));
        data.setVariable(DASH_POTENCY, ctx.modifiers().getFactor(SpellModifiers.POTENCY));

        this.playSound(ctx.world(), caster, ctx.castingTicks(), -1);
        return true;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.APPRENTICE, Elements.FIRE, SpellTypes.ATTACK, SpellAction.POINT, 15, 0, 60)
                .add(DASH_SPEED)
                .add(DefaultProperties.DURATION, 8)
                .add(DefaultProperties.DAMAGE, 3F)
                .add(DefaultProperties.EFFECT_DURATION, 4)
                .build();
    }
}
