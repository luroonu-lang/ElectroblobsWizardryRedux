package com.binaris.wizardry.content.entity.living;

import com.binaris.wizardry.api.client.ParticleBuilder;
import com.binaris.wizardry.setup.registries.client.EBParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.level.Level;

/// Translucent iron golem summoned by the Summon Spectral Golem (`summon_iron_golem`) spell. Owner, lifetime and
/// targeting are handled by the minion system; this class only adds the spectral particles and removes the drops.
public class SpectralGolem extends IronGolem {

    public SpectralGolem(EntityType<? extends IronGolem> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.setPlayerCreated(true);
    }

    @Override
    public void tick() {
        super.tick();

        if (!level().isClientSide) return;

        if (tickCount == 1) {
            for (int i = 0; i < 15; i++) {
                level().addParticle(ParticleTypes.LARGE_SMOKE, getX() + random.nextFloat() - 0.5f,
                        getY() + random.nextFloat() * 2, getZ() + random.nextFloat() - 0.5f, 0, 0, 0);
            }
        }

        double x = getX() - getBbWidth() / 2 + random.nextFloat() * getBbWidth();
        double y = getY() + getBbHeight() * random.nextFloat() + 0.2f;
        double z = getZ() - getBbWidth() / 2 + random.nextFloat() * getBbWidth();
        ParticleBuilder.create(EBParticles.DUST).pos(x, y, z).color(0.7f, 0.9f, 1).shaded(true).spawn(level());
    }

    @Override
    public int getExperienceReward() {
        return 0;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }
}
