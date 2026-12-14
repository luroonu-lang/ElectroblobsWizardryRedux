package com.binaris.wizardry.content.spell.sorcery;

import com.binaris.wizardry.api.content.data.IStoredSpellVar;
import com.binaris.wizardry.api.content.data.SpellManagerData;
import com.binaris.wizardry.api.content.data.StoredSpellVar;
import com.binaris.wizardry.api.content.data.VarPersistence;
import com.binaris.wizardry.api.content.spell.Spell;
import com.binaris.wizardry.api.content.spell.SpellAction;
import com.binaris.wizardry.api.content.spell.SpellTypes;
import com.binaris.wizardry.api.content.spell.internal.PlayerCastContext;
import com.binaris.wizardry.api.content.spell.properties.SpellProperties;
import com.binaris.wizardry.api.content.spell.properties.SpellProperty;
import com.binaris.wizardry.content.block.TransportationStoneBlock;
import com.binaris.wizardry.core.integrations.ArtifactChannel;
import com.binaris.wizardry.core.networking.s2c.TransportationS2C;
import com.binaris.wizardry.core.platform.Services;
import com.binaris.wizardry.setup.registries.EBItems;
import com.binaris.wizardry.setup.registries.Elements;
import com.binaris.wizardry.setup.registries.SpellTiers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/// Teleports the caster to a remembered circle of stones of transportation (see [TransportationStoneBlock]) after a
/// short countdown. With the Ancient Compass charm up to four circles are remembered, and the caster picks one by
/// looking at its marker (drawn by `TransportationMarkerRender`).
///
/// Ported from the 1.12.2 version of Electroblob's Wizardry.
public class Transportation extends Spell {
    public static final SpellProperty<Integer> TELEPORT_COUNTDOWN = SpellProperty.intProperty("teleport_countdown", 75);
    public static final int MAX_REMEMBERED_LOCATIONS = 4;

    /// A remembered stone circle: the position of its centre and the dimension it's in.
    public record Location(BlockPos pos, ResourceKey<Level> dimension) {
        public static final Codec<Location> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Location::pos),
                Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(Location::dimension)
        ).apply(instance, Location::new));
    }

    /// The remembered stone circles, the most recent (or last selected) one last. Always replace the whole list with
    /// [#setLocations] instead of changing the one returned by [#getLocations].
    public static final IStoredSpellVar<List<Location>> LOCATIONS_KEY = new StoredSpellVar<>("stoneCirclePos",
            Location.CODEC.listOf().xmap(list -> (List<Location>) new ArrayList<>(list), list -> list), VarPersistence.ALWAYS).setSynced();
    public static final IStoredSpellVar<Integer> COUNTDOWN_KEY = StoredSpellVar.ofInt("tpCountdown", VarPersistence.NEVER).withTicker(Transportation::update);

    public Transportation() {
        Services.OBJECT_DATA.spellStoredVariables(LOCATIONS_KEY, COUNTDOWN_KEY);
    }

    @Override
    public boolean requiresPacket() {
        return false;
    }

    @Override
    public boolean canCastByEntity() {
        return false;
    }

    @Override
    public boolean canCastByLocation() {
        return false;
    }

    /// Returns a modifiable copy of the player's remembered stone circles.
    public static List<Location> getLocations(Player player) {
        List<Location> locations = Services.OBJECT_DATA.getSpellManagerData(player).getVariable(LOCATIONS_KEY);
        return locations == null ? new ArrayList<>() : new ArrayList<>(locations);
    }

    public static void setLocations(Player player, List<Location> locations) {
        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(player);
        data.setVariable(LOCATIONS_KEY, new ArrayList<>(locations));
        if (!player.level().isClientSide) data.sync();
    }

    @Override
    public boolean cast(PlayerCastContext ctx) {
        Player caster = ctx.caster();
        Level world = ctx.world();
        SpellManagerData data = Services.OBJECT_DATA.getSpellManagerData(caster);

        Integer countdown = data.getVariable(COUNTDOWN_KEY);
        if (countdown != null && countdown > 0) return false;

        List<Location> locations = getLocations(caster);
        if (locations.isEmpty()) {
            message(caster, "undefined");
            return false;
        }

        if (ArtifactChannel.isEquipped(caster, EBItems.CHARM_TRANSPORTATION.get())) {
            List<Location> locationsInDimension = locations.stream().filter(l -> l.dimension() == world.dimension()).toList();
            if (locationsInDimension.isEmpty()) {
                message(caster, "wrongdimension");
                return false;
            }

            Location destination = getLocationAimedAt(caster, locationsInDimension, 1);
            if (destination == null) return false; // None of them were aimed at

            if (attemptTravelTo(ctx, destination.pos())) {
                // Move the selected destination to the end of the list, making it the 'most recent' one, which is
                // where update() looks for it
                locations.remove(destination);
                locations.add(destination);
                setLocations(caster, locations);
                return true;
            }
            return false;
        }

        Location destination = locations.get(locations.size() - 1); // The most recent one, or the only one
        if (destination.dimension() != world.dimension()) {
            message(caster, "wrongdimension");
            return false;
        }
        return attemptTravelTo(ctx, destination.pos());
    }

    private boolean attemptTravelTo(PlayerCastContext ctx, BlockPos destination) {
        Player caster = ctx.caster();
        if (!TransportationStoneBlock.testForCircle(ctx.world(), destination)) {
            message(caster, "missing");
            return false;
        }

        if (!ctx.world().isClientSide) {
            this.playSound(ctx.world(), caster, ctx.castingTicks(), -1);
            caster.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 150, 0));
            Services.OBJECT_DATA.getSpellManagerData(caster).setVariable(COUNTDOWN_KEY, property(TELEPORT_COUNTDOWN));
        }
        return true;
    }

    private static Integer update(Player player, Integer countdown) {
        if (countdown == null || countdown <= 0) return 0;
        if (player.level().isClientSide) return countdown;

        List<Location> locations = getLocations(player);
        if (locations.isEmpty()) return 0;

        // If the location was selected, either it was already at the end of the list or it was moved there
        Location destination = locations.get(locations.size() - 1);

        if (countdown == 1 && destination.dimension() == player.level().dimension()) {
            teleport(player, destination.pos());
        }
        return countdown - 1;
    }

    private static void teleport(Player player, BlockPos destination) {
        double x = destination.getX() + 0.5, y = destination.getY(), z = destination.getZ() + 0.5;

        Entity mount = player.getVehicle();
        if (mount != null) player.stopRiding();

        player.teleportTo(x, y, z);

        if (mount != null && ArtifactChannel.isEquipped(player, EBItems.CHARM_MOUNT_TELEPORTING.get())) {
            mount.teleportTo(x, y, z);
            player.startRiding(mount);
        }

        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0));
        if (player.level() instanceof ServerLevel level) {
            Services.NETWORK_HELPER.sendToDimension(level.getServer(), new TransportationS2C(destination), level.dimension());
        }
    }

    private void message(Player caster, String key) {
        if (!caster.level().isClientSide) caster.displayClientMessage(Component.translatable(getDescriptionId() + "." + key), true);
    }

    // The following methods are also used by the marker renderer, so the selection always matches what is drawn

    /// Returns the location from the given list that the player is aiming at, or null if they are not aiming at any.
    public static @Nullable Location getLocationAimedAt(Player player, List<Location> locations, float partialTicks) {
        return locations.stream()
                .filter(l -> isLocationAimedAt(player, l.pos(), partialTicks))
                .min(Comparator.comparingDouble(l -> getLookDeviationAngle(player, l.pos(), partialTicks)))
                .orElse(null);
    }

    public static boolean isLocationAimedAt(Player player, BlockPos pos, float partialTicks) {
        double distance = Vec3.atCenterOf(pos).distanceTo(player.getEyePosition(partialTicks));
        return getLookDeviationAngle(player, pos, partialTicks) < getIconSize(distance);
    }

    /// The angle, in radians, between the player's look vector and the direction of the given block.
    public static double getLookDeviationAngle(Player player, BlockPos pos, float partialTicks) {
        Vec3 direction = Vec3.atCenterOf(pos).subtract(player.getEyePosition(partialTicks));
        Vec3 look = player.getViewVector(partialTicks);
        return Math.acos(direction.dot(look) / direction.length());
    }

    public static double getIconSize(double distance) {
        return 0.05 + 2 / (distance + 5);
    }

    @Override
    protected @NotNull SpellProperties properties() {
        return SpellProperties.builder()
                .assignBaseProperties(SpellTiers.ADVANCED, Elements.SORCERY, SpellTypes.UTILITY, SpellAction.POINT_UP, 100, 20, 100)
                .add(TELEPORT_COUNTDOWN)
                .build();
    }
}
