package com.binaris.wizardry.client.model;

import com.binaris.wizardry.WizardryMainMod;
import com.binaris.wizardry.content.entity.construct.IceBarrierConstruct;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import org.jetbrains.annotations.NotNull;

/// A diamond-shaped slab of ice with a thicker core. Ported from the 1.12.2 `ModelIceBarrier`.
public class IceBarrierModel extends EntityModel<IceBarrierConstruct> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(WizardryMainMod.location("ice_barrier"), "main");
    private final ModelPart mainGroup;

    public IceBarrierModel(ModelPart root) {
        this.mainGroup = root.getChild("mainGroup");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild("mainGroup", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-14.5F, -14.5F, -1.5F, 29.0F, 29.0F, 3.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 32).addBox(-9.0F, -9.0F, -4.0F, 18.0F, 18.0F, 8.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 24.0F, 0.0F, 0.0F, 0.0F, 0.7854F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(@NotNull IceBarrierConstruct entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
    }

    @Override
    public void renderToBuffer(@NotNull PoseStack poseStack, @NotNull VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        mainGroup.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
