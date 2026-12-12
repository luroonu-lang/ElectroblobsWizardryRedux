package com.binaris.wizardry.content.spell.necromancy;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.CastContext;
import com.binaris.wizardry.api.content.spell.internal.SpellModifiers;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.content.effect.MindControlMobEffect;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.RaySpell;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/// Takes control of the target mob, which then fights the caster's enemies (see [MindControlMobEffect]). Players,
/// wizards, bosses and blacklisted creatures resist.
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class MindControl extends RaySpell {
    @Override
    public boolean canCastByEntity() {
        return false;
    }

    @Override
    public boolean canCastByLocation() {
        return false;
    }

    @Override
    protected boolean onEntityHit(CastContext ctx, EntityHitResult entityHit, Vec3 origin) {
        if (!(entityHit.getEntity() instanceof LivingEntity target)) return false;
        Level world = ctx.world();
        LivingEntity caster = ctx.caster();

        if (!MindControlMobEffect.canControl(target)) {
            if (!world.isClientSide && caster instanceof Player player) {
                player.displayClientMessage(Component.translatable("spell.resist", target.getDisplayName(),
                        Component.translatable(getDescriptionId())), true);
            }
        } else if (target instanceof Mob mob && caster != null) {
            if (!world.isClientSide) {
                MindControlMobEffect.startControlling(mob, caster,
                        (int) ctx.modifiers().get(SpellModifiers.DURATION, property(DefaultProperties.EFFECT_DURATION)));
                // If no valid target is found, this just acts like mind trick
                if (!MindControlMobEffect.findMindControlTarget(mob, caster)) mob.setTarget(null);
            }

            // Wololo!
            if (mob instanceof Sheep sheep && sheep.getColor() == DyeColor.BLUE && EntityUtil.canDamageBlocks(caster, world)) {
                if (!world.isClientSide) {
                    sheep.setColor(DyeColor.RED);
                    world.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.EVOKER_PREPARE_WOLOLO, SoundSource.PLAYERS, 1, 1);
                }
            }
        }

        if (world.isClientSide) {
            for (int i = 0; i < 10; i++) {
                ParticleBuilder.create(EBParticles.DARK_MAGIC, world.random, target.getX(), target.getEyeY(), target.getZ(), 0.25, false)
                        .color(0.8f, 0.2f, 1.0f).spawn(world);
                ParticleBuilder.create(EBParticles.DARK_MAGIC, world.random, target.getX(), target.getEyeY(), target.getZ(), 0.25, false)
                        .color(0.2f, 0.04f, 0.25f).spawn(world);
            }
        }
        return true;
    }

    @Override
    protected boolean onBlockHit(CastContext ctx, BlockHitResult blockHit, Vec3 origin) {
        return false;
    }

    @Override
    protected boolean onMiss(CastContext ctx, Vec3 origin, Vec3 direction) {
        return false;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.NECROMANCY, SpellTypes.ATTACK, SpellAction.POINT, 40, 10, 150)
                .add(DefaultProperties.RANGE, 8F)
                .add(DefaultProperties.EFFECT_DURATION, 600)
                .build();
    }
}
