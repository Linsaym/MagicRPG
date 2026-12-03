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

final class MeridianKeeperModel extends EntityModel<MeridianKeeperModel.State> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(MagicRpg.id("meridian_keeper"), "main");

    enum Bone { BODY, RAM, GAUNTLET, NEEDLE }

    static final class State extends LivingEntityRenderState {
        boolean awakened;
        Map<Bone, BoneTransform> pose = Map.of();
    }

    private final ModelPart needle;
    private final Map<Bone, ModelPart> bones;

    MeridianKeeperModel(ModelPart root) {
        super(root);
        var body = root.getChild("body");
        needle = body.getChild("needle");
        bones = Map.of(Bone.BODY, body, Bone.RAM, body.getChild("ram"),
            Bone.GAUNTLET, body.getChild("gauntlet"), Bone.NEEDLE, needle);
    }

    static LayerDefinition createLayer() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-15, -39, -8, 30, 32, 16)
            .texOffs(94, 0).addBox(-12, -9, -7, 24, 9, 12)
            .texOffs(168, 0).addBox(-8, -35, 8, 16, 23, 5)
            .texOffs(212, 0).addBox(-8, -48, -5, 16, 10, 6)
            .texOffs(0, 50).addBox(-14, -41, -9.1F, 28, 30, 1)
            .texOffs(144, 117).addBox(-5, -9, -9, 10, 8, 2)
            .texOffs(0, 148).addBox(-13, -9, -8, 8, 8, 3)
            .texOffs(0, 148).addBox(5, -9, -8, 8, 8, 3), PartPose.offset(0, 4, 0));
        body.addOrReplaceChild("needle", CubeListBuilder.create()
            .texOffs(60, 50).addBox(-1.5F, -11, -1, 3, 13, 2)
            .texOffs(72, 50).addBox(-3, -3, -1.5F, 6, 6, 3),
            PartPose.offsetAndRotation(0, -26, -10.6F, 0, 0, .69F));
        shoulders(body);
        arms(body);
        leg(root, "left_leg", 8);
        leg(root, "right_leg", -8);
        return LayerDefinition.create(mesh, 256, 256);
    }

    private static void shoulders(PartDefinition body) {
        body.addOrReplaceChild("furnace", CubeListBuilder.create()
            .texOffs(100, 50).addBox(-7, -5, -7, 14, 11, 14)
            .texOffs(158, 50).addBox(-5, -15, 0, 4, 10, 5)
            .texOffs(178, 50).addBox(1, -12, 0, 4, 7, 5)
            .texOffs(198, 50).addBox(-6, -17, -1, 6, 3, 7)
            .texOffs(198, 50).addBox(0, -14, -1, 6, 3, 7), PartPose.offset(-18, -35, 0));
        body.addOrReplaceChild("pauldron", CubeListBuilder.create()
            .texOffs(0, 84).addBox(-6, -5, -7, 13, 5, 14)
            .texOffs(0, 84).addBox(-5, -1, -8, 13, 5, 14)
            .texOffs(0, 84).addBox(-4, 3, -9, 13, 5, 14)
            .texOffs(186, 117).addBox(-5, -5, -9.3F, 2, 13, 16),
            PartPose.offsetAndRotation(18, -35, 0, 0, 0, -.14F));
    }

    private static void arms(PartDefinition body) {
        body.addOrReplaceChild("ram", CubeListBuilder.create()
            .texOffs(56, 84).addBox(-4.5F, -2, -5, 9, 17, 10)
            .texOffs(96, 84).addBox(-7, 15, -8, 14, 12, 13)
            .texOffs(198, 84).addBox(-6, 27, -6, 4, 5, 9)
            .texOffs(198, 84).addBox(-2, 27, -6, 4, 5, 9)
            .texOffs(198, 84).addBox(2, 27, -6, 4, 5, 9),
            PartPose.offsetAndRotation(-18.5F, -31, 0, -.13F, 0, .09F));
        body.addOrReplaceChild("gauntlet", CubeListBuilder.create()
            .texOffs(56, 84).addBox(-4.5F, -2, -5, 9, 17, 10)
            .texOffs(152, 84).addBox(-5.5F, 15, -6, 11, 11, 11)
            .texOffs(198, 84).addBox(-4, 26, -5, 4, 5, 9)
            .texOffs(198, 84).addBox(0, 26, -5, 4, 5, 9),
            PartPose.offsetAndRotation(18.5F, -31, 0, -.1F, 0, -.09F));
    }

    private static void leg(PartDefinition root, String name, int x) {
        root.addOrReplaceChild(name, CubeListBuilder.create()
            .texOffs(0, 117).addBox(-5, -1, -4, 10, 21, 10)
            .texOffs(42, 117).addBox(-6, 14, -8, 12, 6, 14)
            .texOffs(96, 117).addBox(-5.5F, 16, -11, 5, 4, 5)
            .texOffs(96, 117).addBox(.5F, 16, -11, 5, 4, 5)
            .texOffs(118, 117).addBox(-5, 6, -6, 10, 5, 2), PartPose.offset(x, 4, 0));
    }

    @Override
    public void setupAnim(State state) {
        super.setupAnim(state);
        if (state.pose.isEmpty()) {
            needle.zRot += Mth.sin(state.ageInTicks * .11F) * .035F;
        }
        BossModelAnimator.apply(state.pose, bones);
    }
}
