package com.binaris.wizardry.content.effect;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.api.content.data.SpellManagerData;
import com.binaris.wizardry.api.content.effect.MagicMobEffect;
import com.binaris.wizardry.api.content.item.IManaItem;
import com.binaris.wizardry.api.content.util.EntityUtil;
import com.binaris.wizardry.content.spell.necromancy.SoulSiphon;
import com.binaris.wizardry.core.MobEffectContext;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.Spells;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/// Soul siphon: every hostile creature (or player) the user kills refills the first wand or other mana item in their
/// hands or hotbar that isn't full, by [SoulSiphon#MANA_PER_KILL] plus a bit more for tougher victims. Each cast can
/// give back at most [SoulSiphon#MANA_LIMIT] in all (see [SoulSiphon#REMAINING_MANA]), so a mob farm can't turn it into
/// endless mana. Summoned creatures and passive animals give nothing.
public class SoulSiphonMobEffect extends MagicMobEffect {
    public SoulSiphonMobEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x4a1a6b);
    }

    @Override
    public void onKillEntity(LivingEntity user, LivingEntity deadEntity, DamageSource source, MobEffectContext context) {
        if (!(user instanceof Player player) || user.level().isClientSide || deadEntity == user) return;
        if (!(deadEntity instanceof Enemy || deadEntity instanceof Player) || Services.OBJECT_DATA.isMinion(deadEntity)) return;

        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(player);
        Integer remaining = data.getVariable(SoulSiphon.REMAINING_MANA);
        if (remaining == null || remaining <= 0) return;

        ItemStack stack = EntityUtil.getHotBarAndHandItems(player).stream()
                .filter(s -> s.getItem() instanceof IManaItem manaItem && !manaItem.isManaFull(s))
                .findFirst().orElse(null);
        if (stack == null) return;

        // Tougher victims give a little more: a zombie (20 health) gives 6, a creeper the same, a spider 5
        int gain = Spells.SOUL_SIPHON.property(SoulSiphon.MANA_PER_KILL) + Math.min(4, (int) (deadEntity.getMaxHealth() / 10));
        gain = Math.min(gain, remaining);
        ((IManaItem) stack.getItem()).rechargeMana(stack, gain);
        data.setVariable(SoulSiphon.REMAINING_MANA, remaining - gain);

        if (user.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SOUL, deadEntity.getX(), deadEntity.getY() + deadEntity.getBbHeight() / 2,
                    deadEntity.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
        }
    }

    @Override
    public void spawnCustomParticle(Level world, double x, double y, double z) {
        ParticleBuilder.create(EBParticles.DARK_MAGIC).pos(x, y, z).color(0.3f, 0.1f, 0.4f).spawn(world);
    }
}
