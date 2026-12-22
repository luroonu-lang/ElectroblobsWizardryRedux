package com.binaris.wizardry.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Allows ray traces without an entity, for spells cast from a location. Forge already does, but the vanilla constructor
/// used on Fabric crashes when the entity is null.
@Mixin(ClipContext.class)
public abstract class ClipContextMixin {
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/shapes/CollisionContext;of(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/phys/shapes/CollisionContext;"))
    private CollisionContext EBWIZARDRY$allowNullEntity(Entity entity, Operation<CollisionContext> original) {
        return entity == null ? CollisionContext.empty() : original.call(entity);
    }
}
