package com.binaris.wizardry.client.effect;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.api.content.item.ICastItem;
import com.binaris.wizardry.content.spell.sorcery.Transportation;
import com.binaris.wizardry.core.integrations.ArtifactChannel;
import com.binaris.wizardry.setup.registries.EBItems;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;

/// Draws a marker over each remembered stone circle in the current dimension while the player holds a wand with
/// [Transportation] selected and wears the Ancient Compass charm. The marker being aimed at, which is the one the spell
/// will travel to, is highlighted and labelled with its coordinates.
///
/// Ported from the 1.12.2 `RenderTransportationUI`.
public final class TransportationMarkerRender {
    private static final ResourceLocation TEXTURE = WizardryMainMod.location("textures/gui/transportation_marker.png");
    private static final int LABEL_COLOUR = 0x86ff65;

    private TransportationMarkerRender() {
    }

    public static void render(Camera camera, PoseStack poseStack, float partialTicks) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !mc.options.getCameraType().isFirstPerson()) return;
        if (!isHoldingTransportation(player) || !ArtifactChannel.isEquipped(player, EBItems.CHARM_TRANSPORTATION.get())) return;

        List<Transportation.Location> locations = Transportation.getLocations(player).stream()
                .filter(l -> l.dimension() == player.level().dimension()).toList();
        if (locations.isEmpty()) return;

        Transportation.Location target = Transportation.getLocationAimedAt(player, locations, partialTicks);
        Vec3 origin = player.getEyePosition(partialTicks);
        // Markers are placed relative to the eyes, which can be a bit off the camera because of view bobbing
        Vec3 eyeOffset = origin.subtract(camera.getPosition());
        // The marker lines up best when drawn at its real distance, but anything beyond the far plane isn't drawn,
        // so the distance is capped and the size scaled to match
        double distanceCap = mc.options.getEffectiveRenderDistance() * 16 - 8;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, TEXTURE);

        for (Transportation.Location location : locations) {
            Vec3 position = Vec3.atCenterOf(location.pos()).subtract(origin);
            double distance = position.length();
            double displayDist = Math.min(distance, distanceCap);
            double factor = displayDist / distance;

            // Enlarges the marker with a smooth animation as the player looks towards it
            double angle = Transportation.getLookDeviationAngle(player, location.pos(), partialTicks);
            double iconSize = Transportation.getIconSize(distance);
            double proximityFactor = Math.max(0, Math.pow(1 - angle / iconSize * angle / iconSize, 3));
            iconSize *= 1 + 0.3 * proximityFactor;
            iconSize *= displayDist; // Perspective
            float size = (float) iconSize;
            float f = location.equals(target) ? 1 : 0.5f;

            poseStack.pushPose();
            poseStack.translate(eyeOffset.x + position.x * factor, eyeOffset.y + position.y * factor, eyeOffset.z + position.z * factor);
            poseStack.mulPose(camera.rotation());
            Matrix4f matrix = poseStack.last().pose();

            BufferBuilder buffer = Tesselator.getInstance().getBuilder();
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            // Local +x points to the viewer's left once the camera rotation is applied, hence the flipped u
            buffer.vertex(matrix, -size, -size, 0).uv(1, 1).color(f, 1, f, f).endVertex();
            buffer.vertex(matrix, -size, size, 0).uv(1, 0).color(f, 1, f, f).endVertex();
            buffer.vertex(matrix, size, size, 0).uv(0, 0).color(f, 1, f, f).endVertex();
            buffer.vertex(matrix, size, -size, 0).uv(0, 1).color(f, 1, f, f).endVertex();
            BufferUploader.drawWithShader(buffer.end());
            poseStack.popPose();

            if (location.equals(target)) {
                drawLabel(mc.font, camera, poseStack, location.pos(), eyeOffset.add(position.scale(factor)).add(0, iconSize * 1.5, 0),
                        (float) displayDist * 0.2f);
                // The label's batch changes the render state, so set it up again for the next markers
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.disableDepthTest();
                RenderSystem.disableCull();
                RenderSystem.depthMask(false);
                RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
                RenderSystem.setShaderTexture(0, TEXTURE);
            }
        }

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    private static void drawLabel(Font font, Camera camera, PoseStack poseStack, BlockPos pos, Vec3 offset, float scale) {
        String label = pos.getX() + ", " + pos.getY() + ", " + pos.getZ();

        poseStack.pushPose();
        poseStack.translate(offset.x, offset.y, offset.z);
        poseStack.mulPose(camera.rotation());
        // Same orientation and scale as a name tag
        poseStack.scale(-0.025f * scale, -0.025f * scale, 0.025f * scale);

        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        font.drawInBatch(label, -font.width(label) / 2f, 0, LABEL_COLOUR, false, poseStack.last().pose(), buffers,
                Font.DisplayMode.SEE_THROUGH, 0x40000000, LightTexture.FULL_BRIGHT);
        buffers.endBatch();
        poseStack.popPose();
    }

    private static boolean isHoldingTransportation(Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof ICastItem castItem && castItem.getCurrentSpell(stack) instanceof Transportation) {
                return true;
            }
        }
        return false;
    }
}
