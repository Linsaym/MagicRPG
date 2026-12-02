package io.github.magicrpg.client;

import io.github.magicrpg.MagicRpg;
import io.github.magicrpg.boss.animation.BoneTransform;
import io.github.magicrpg.client.animation.BossModelAnimator;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

final class RiftWeaverModel extends EntityModel<RiftWeaverModel.State> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(MagicRpg.id("rift_weaver"), "main");

    enum Bone { BODY, LEFT_ARM, RIGHT_ARM, LEFT_CLAW, RIGHT_CLAW }

    static final class State extends LivingEntityRenderState {
        Map<Bone, BoneTransform> pose = Map.of();
    }

    private final Map<Bone, ModelPart> bones;
    private final ModelPart[] firstTripod;
    private final ModelPart[] secondTripod;

    RiftWeaverModel(ModelPart root) {
        super(root);
        var body = root.getChild("body");
        var left = root.getChild("left_arm");
        var right = root.getChild("right_arm");
        bones = Map.of(Bone.BODY, body, Bone.LEFT_ARM, left, Bone.RIGHT_ARM, right,
            Bone.LEFT_CLAW, left.getChild("claw"), Bone.RIGHT_CLAW, right.getChild("claw"));
        firstTripod = new ModelPart[]{left, root.getChild("left_rear"), root.getChild("right_middle")};
        secondTripod = new ModelPart[]{right, root.getChild("right_rear"), root.getChild("left_middle")};
    }

    static LayerDefinition createLayer() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-21, -6, -18, 42, 13, 36)
            .texOffs(0, 51).addBox(-17, -12, -14, 34, 8, 30)
            .texOffs(0, 91).addBox(-15, -4, -27, 30, 10, 17)
            .texOffs(0, 128).addBox(-11, 4, -24, 22, 8, 14),
            PartPose.offset(0, -2, 0));
        body.addOrReplaceChild("visor", CubeListBuilder.create()
            .texOffs(0, 120).addBox(-11, -2, -1, 22, 4, 1),
            PartPose.offset(0, 3.2F, -27.05F));
        for (int side : new int[]{-1, 1}) {
            var suffix = side < 0 ? "left" : "right";
            body.addOrReplaceChild(suffix + "_face", CubeListBuilder.create()
                .texOffs(49, 119).addBox(-4, -2, -1, 8, 4, 1),
                PartPose.offsetAndRotation(side * 13.55F, 3.2F, -25.6F, 0, -side * .49F, 0));
            body.addOrReplaceChild(suffix + "_plate", CubeListBuilder.create()
                .texOffs(156, 0).addBox(-6.5F, -4, -14, 13, 8, 27)
                .texOffs(96, 92).addBox(-2, -17, -8, 6, 17, 5)
                .texOffs(96, 92).addBox(-2, -14, 3, 6, 17, 5),
                PartPose.offsetAndRotation(side * 20, -5, -1, -.14F, side * .27F, side * .23F));
            hindLeg(root, suffix + "_rear", side, 12, 2.17F);
            hindLeg(root, suffix + "_middle", side, 0, 1.47F);
            foreleg(root, suffix + "_arm", side);
        }
        for (int index = 0; index < 3; index++) {
            body.addOrReplaceChild("crest_" + index, CubeListBuilder.create()
                .texOffs(120, 92).addBox(-3, -20 + index * 2, -3, 6, 24, 7),
                PartPose.offsetAndRotation(0, -9, 13 - index * 9, -.2F, 0, 0));
        }
        return LayerDefinition.create(mesh, 256, 256);
    }

    private static void hindLeg(PartDefinition root, String name, int side, int z, float angle) {
        var leg = root.addOrReplaceChild(name, CubeListBuilder.create()
            .texOffs(0, 154).addBox(-4.5F, -4, -21, 9, 9, 22),
            PartPose.offsetAndRotation(side * 19, 4, z, .03F, -side * angle, 0));
        var shin = leg.addOrReplaceChild("shin", CubeListBuilder.create()
            .texOffs(64, 154).addBox(-3.5F, -3, -17, 7, 7, 19),
            PartPose.offsetAndRotation(0, -1, -19, .87F, side * .13F, 0));
        shin.addOrReplaceChild("hook", CubeListBuilder.create()
            .texOffs(119, 154).addBox(-3, -2, -8, 6, 9, 10),
            PartPose.offsetAndRotation(0, 0, -15, .51F, 0, 0));
    }

    private static void foreleg(PartDefinition root, String name, int side) {
        var arm = root.addOrReplaceChild(name, CubeListBuilder.create()
            .texOffs(156, 36).addBox(-6, -5, -19, 12, 10, 21),
            PartPose.offsetAndRotation(side * 21, 2, -10, .05F, -side * .68F, 0));
        arm.addOrReplaceChild("claw", CubeListBuilder.create()
            .texOffs(156, 70).addBox(-6.5F, -4, -17, 13, 10, 19)
            .texOffs(156, 103).addBox(-7, -1, -24, 5, 8, 12)
            .texOffs(156, 103).addBox(2, -1, -24, 5, 8, 12)
            .texOffs(119, 154).addBox(-3, 3, -19, 6, 9, 10),
            PartPose.offsetAndRotation(0, 0, -17, .28F, side * .45F, 0));
    }

    @Override
    public void setupAnim(State state) {
        super.setupAnim(state);
        float stride = Math.min(1, state.walkAnimationSpeed * 1.5F);
        float phase = state.walkAnimationPos * .85F;
        step(firstTripod, phase, stride);
        step(secondTripod, phase + Mth.PI, stride);
        var body = bones.get(Bone.BODY);
        body.y += Mth.abs(Mth.sin(phase)) * stride;
        body.zRot += Mth.sin(phase) * stride * .045F;
        BossModelAnimator.apply(state.pose, bones);
        if (state.pose.isEmpty()) {
            bones.get(Bone.LEFT_CLAW).xRot += Mth.sin(state.ageInTicks * .08F) * .07F;
            bones.get(Bone.RIGHT_CLAW).xRot += Mth.sin(state.ageInTicks * .08F + 1) * .07F;
        }
    }

    private static void step(ModelPart[] tripod, float phase, float stride) {
        float swing = Mth.cos(phase) * stride * .24F;
        float lift = Math.max(0, Mth.sin(phase)) * stride;
        for (var leg : tripod) {
            leg.yRot += leg.x < 0 ? swing : -swing;
            leg.xRot -= lift * .13F;
            leg.y -= lift * 2;
        }
    }
}
