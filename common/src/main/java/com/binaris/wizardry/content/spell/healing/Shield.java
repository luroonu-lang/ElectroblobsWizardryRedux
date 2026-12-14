package com.binaris.wizardry.content.spell.healing;

import com.binaris.wizardry.api.content.data.ISpellVar;
import com.binaris.wizardry.api.content.data.SpellManagerData;
import com.binaris.wizardry.api.content.data.SpellVar;
import com.binaris.wizardry.api.content.data.VarPersistence;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.entity.ShieldEntity;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/// Continuous spell: while held, the caster gets a short resistance effect and a [ShieldEntity] floats in front of
/// them, blocking projectiles. The shield is server-side only (it's a synced entity), so the client never spawns its
/// own copy as the 1.12 version did.
public class Shield extends Spell {
    public static final ISpellVar<ShieldEntity> SHIELD_KEY = new SpellVar<>(VarPersistence.NEVER);
    /// How long a shield lasts when it isn't held up by a continuous cast (auto-shield amulet, commands...).
    public static final int AUTO_SHIELD_LIFETIME = 20;

    /// @return the shield currently raised by the given player, or null if there's none.
    public static ShieldEntity getShield(Player player) {
        ShieldEntity shield = Services.OBJECT_DATA.getSpellManagerData(player).getVariable(SHIELD_KEY);
        return shield == null || shield.isRemoved() ? null : shield;
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        Player caster = ctx.caster();
        Level level = ctx.world();

        if (!level.isClientSide) {
            caster.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 10,
                    property(DefaultProperties.EFFECT_STRENGTH), false, false));

            SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(caster);
            ShieldEntity shield = data.getVariable(SHIELD_KEY);

            if (shield == null || shield.isRemoved()) {
                shield = new ShieldEntity(level, caster);
                level.addFreshEntity(shield);
                data.setVariable(SHIELD_KEY, shield);
            }

            // Cast without holding a casting item (auto-shield amulet, commands...): keep the shield up briefly
            shield.setLifetime(caster.isUsingItem() ? -1 : AUTO_SHIELD_LIFETIME);
        }

        this.playSound(level, caster, ctx.castingTicks(), -1);
        return true;
    }

    @Override
    public void endCast(CastContext ctx) {
        if (ctx.world().isClientSide || !(ctx.caster() instanceof Player player)) return;

        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(player);
        ShieldEntity shield = data.getVariable(SHIELD_KEY);
        if (shield != null) shield.discard();
        data.setVariable(SHIELD_KEY, null);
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
    public boolean isInstantCast() {
        return false;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.APPRENTICE, Elements.HEALING, SpellTypes.DEFENCE, SpellAction.BLOCK, 5, 0, 0)
                .add(DefaultProperties.EFFECT_STRENGTH, 0)
                .build();
    }
}
