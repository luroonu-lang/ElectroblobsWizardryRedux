package com.binaris.wizardry.content.spell.earth;

import com.binaris.wizardry.api.content.data.MinionData;
import com.binaris.wizardry.api.content.event.EBLivingDeathEvent;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.content.spell.DefaultProperties;
import com.binaris.wizardry.content.spell.abstr.MinionSpell;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Silverfish;
import org.jetbrains.annotations.NotNull;

/// Summons a swarm of silverfish. Like in 1.12.2, every creature a summoned silverfish kills releases one to four more
/// silverfish where it fell, for up to [#MAX_GENERATIONS] generations. The new ones belong to the same caster and live
/// as long as the first ones did.
///
/// Summoned silverfish don't hide in stone or wake up wild silverfish: see [MinionData#updateGoals()].
public class SilverfishSwarm extends MinionSpell<Silverfish> {
    /// The silverfish summoned by the spell are the first generation.
    public static final int MAX_GENERATIONS = 5;
    /// Prefix of the entity tag that holds a silverfish's generation, after the first one.
    private static final String GENERATION_TAG = "ebwizardry.silverfish_generation_";

    public SilverfishSwarm() {
        super(level -> new Silverfish(EntityType.SILVERFISH, level));
        this.soundValues(1, 1.1f, 0.1f);
    }

    public static void onLivingDeath(EBLivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;
        if (!(event.getSource().getEntity() instanceof Silverfish killer) || !Services.OBJECT_DATA.isMinion(killer)) return;

        int generation = getGeneration(killer);
        if (generation >= MAX_GENERATIONS) return;

        MinionData killerData = Services.OBJECT_DATA.getMinionData(killer);
        int count = level.random.nextInt(4) + 1;

        for (int i = 0; i < count; i++) {
            Silverfish silverfish = new Silverfish(EntityType.SILVERFISH, level);
            silverfish.moveTo(victim.getX(), victim.getY(), victim.getZ(), level.random.nextFloat() * 360, 0);

            MinionData data = Services.OBJECT_DATA.getMinionData(silverfish);
            data.setSummoned(true);
            data.setOwnerUUID(killerData.getOwnerUUID());
            data.setLifetime(killerData.getLifetime());
            data.setShouldFollowOwner(killerData.shouldFollowOwner());
            data.setShouldDeleteGoals(killerData.shouldDeleteGoals());
            data.setSearchNearbyTargets(killerData.searchNearbyTargets());

            silverfish.finalizeSpawn(level, level.getCurrentDifficultyAt(silverfish.blockPosition()), MobSpawnType.MOB_SUMMONED, null, null);
            silverfish.setCanPickUpLoot(false);
            silverfish.addTag(GENERATION_TAG + (generation + 1));
            level.addFreshEntity(silverfish);
        }
    }

    private static int getGeneration(Silverfish silverfish) {
        for (String tag : silverfish.getTags()) {
            if (!tag.startsWith(GENERATION_TAG)) continue;
            try {
                return Integer.parseInt(tag.substring(GENERATION_TAG.length()));
            } catch (NumberFormatException ignored) {
                // Someone else's tag that happens to start the same way: keep looking
            }
        }
        return 1;
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.MASTER, Elements.EARTH, SpellTypes.MINION, SpellAction.SUMMON, 80, 20, 300)
                .add(DefaultProperties.MINION_COUNT, 20)
                .add(DefaultProperties.MINION_LIFETIME, 600)
                .add(DefaultProperties.SUMMON_RADIUS, 3)
                .build();
    }
}
