package com.binaris.wizardry.client.renderer;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.api.content.item.ICastItem;
import com.binaris.wizardry.content.MinionCommands;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/// Draws the arrows of [MinionCommands], visible through walls like in the original mod: one above the selected
/// minion, and another above the creature the player is pointing it at (while sneaking with a wand).
public final class MinionPointerRenderer {
    private static final ResourceLocation POINTER = WizardryMainMod.location("textures/gui/pointer.png");
    private static final ResourceLocation TARGET_POINTER = WizardryMainMod.location("textures/gui/target_pointer.png");

    // The arrow only covers part of its 16x16 texture
    private static final float U = 9f / 16f;
    private static final float V = 11f / 16f;
    private static final float HALF_WIDTH = 0.2f;
    private static final float HALF_HEIGHT = 0.24f;

    // The ray trace for the target is done once per tick rather than for every rendered entity
    private static long cachedTick = -1;
    @Nullable
    private static LivingEntity cachedTarget;

    private MinionPointerRenderer() {
    }

    /// Called after a living entity is rendered, with the pose at the entity's position.
    public static void render(LivingEntity entity, PoseStack poseStack, MultiBufferSource buffers) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        Mob selected = MinionCommands.getSelectedMinion(player);
        if (selected == null) return;

        if (entity == selected) {
            draw(POINTER, entity, poseStack, buffers);
        } else if (entity == getTarget(player, selected)) {
            draw(TARGET_POINTER, entity, poseStack, buffers);
        }
    }

    @Nullable
    private static LivingEntity getTarget(LocalPlayer player, Mob selected) {
        if (!player.isShiftKeyDown() || !(player.getMainHandItem().getItem() instanceof ICastItem
                || player.getOffhandItem().getItem() instanceof ICastItem)) {
            return null;
        }

        long tick = player.level().getGameTime();
        if (tick != cachedTick) {
            cachedTick = tick;
            cachedTarget = MinionCommands.getLookedAtCreature(player);
        }
        return cachedTarget == selected ? null : cachedTarget;
    }

    private static void draw(ResourceLocation texture, LivingEntity entity, PoseStack poseStack, MultiBufferSource buffers) {
        poseStack.pushPose();
        poseStack.translate(0, entity.getBbHeight() + 0.5, 0);
        poseStack.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        poseStack.scale(-1, 1, 1);

        Matrix4f matrix = poseStack.last().pose();
        VertexConsumer consumer = buffers.getBuffer(RenderType.textSeeThrough(texture));

        // Both windings, so the arrow is never culled whichever way the pose ends up facing
        vertex(consumer, matrix, -HALF_WIDTH, HALF_HEIGHT, 0, 0);
        vertex(consumer, matrix, -HALF_WIDTH, -HALF_HEIGHT, 0, V);
        vertex(consumer, matrix, HALF_WIDTH, -HALF_HEIGHT, U, V);
        vertex(consumer, matrix, HALF_WIDTH, HALF_HEIGHT, U, 0);

        vertex(consumer, matrix, HALF_WIDTH, HALF_HEIGHT, U, 0);
        vertex(consumer, matrix, HALF_WIDTH, -HALF_HEIGHT, U, V);
        vertex(consumer, matrix, -HALF_WIDTH, -HALF_HEIGHT, 0, V);
        vertex(consumer, matrix, -HALF_WIDTH, HALF_HEIGHT, 0, 0);

        poseStack.popPose();
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, float x, float y, float u, float v) {
        consumer.vertex(matrix, x, y, 0).color(255, 255, 255, 255).uv(u, v).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }
}
