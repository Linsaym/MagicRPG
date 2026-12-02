package io.github.magicrpg.client;

import static io.github.magicrpg.client.RiftWeaverModel.Bone.BODY;
import static io.github.magicrpg.client.RiftWeaverModel.Bone.LEFT_ARM;
import static io.github.magicrpg.client.RiftWeaverModel.Bone.LEFT_CLAW;
import static io.github.magicrpg.client.RiftWeaverModel.Bone.RIGHT_ARM;
import static io.github.magicrpg.client.RiftWeaverModel.Bone.RIGHT_CLAW;
import static io.github.magicrpg.entity.RiftWeaverFight.COLLAPSE_CLIP;
import static io.github.magicrpg.entity.RiftWeaverFight.COLLAPSE_CONTACT;
import static io.github.magicrpg.entity.RiftWeaverFight.COLLAPSE_END;
import static io.github.magicrpg.entity.RiftWeaverFight.LASH_CLIP;
import static io.github.magicrpg.entity.RiftWeaverFight.LASH_CONTACT;
import static io.github.magicrpg.entity.RiftWeaverFight.LASH_END;
import static io.github.magicrpg.entity.RiftWeaverFight.RESCUE_TICKS;
import static io.github.magicrpg.entity.RiftWeaverFight.SPLINTER_CLIP;
import static io.github.magicrpg.entity.RiftWeaverFight.SPLINTER_CONTACT;
import static io.github.magicrpg.entity.RiftWeaverFight.SPLINTER_END;

import io.github.magicrpg.boss.animation.AnimationClip;
import io.github.magicrpg.boss.animation.BoneTransform;
import io.github.magicrpg.boss.animation.Curve;
import io.github.magicrpg.boss.animation.KeyframeTrack;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class RiftWeaverAnimations {
    static final Map<Integer, AnimationClip<RiftWeaverModel.Bone>> CLIPS = Map.of(
        LASH_CLIP, lash(), SPLINTER_CLIP, splinter(), COLLAPSE_CLIP, collapse());

    private RiftWeaverAnimations() {}

    private static AnimationClip<RiftWeaverModel.Bone> lash() {
        return new AnimationClip<>(LASH_END, Map.of(
            BODY, track(LASH_END, pose(17, -1, -.1F, -.14F), strike(LASH_CONTACT, 1, .14F, .24F),
                pose(29, 1, .1F, .32F)),
            RIGHT_ARM, track(LASH_END, pose(17, -3, -.64F, -.45F), strike(LASH_CONTACT, 1, .43F, .67F),
                pose(29, 1, .35F, .81F)),
            RIGHT_CLAW, track(LASH_END, pose(17, 0, -.37F, -.25F), strike(LASH_CONTACT, 0, .49F, .25F))));
    }

    private static AnimationClip<RiftWeaverModel.Bone> splinter() {
        var arm = track(SPLINTER_END, pose(23, -3, -.54F, 0), strike(SPLINTER_CONTACT, 2, .64F, 0),
            pose(37, 1, .55F, 0));
        var claw = track(SPLINTER_END, pose(24, 0, -.45F, 0), strike(SPLINTER_CONTACT, 0, .67F, 0));
        return new AnimationClip<>(SPLINTER_END, Map.of(
            BODY, track(SPLINTER_END, pose(23, -2, -.08F, 0), strike(SPLINTER_CONTACT, 1.6F, .2F, 0)),
            LEFT_ARM, arm, RIGHT_ARM, arm, LEFT_CLAW, claw, RIGHT_CLAW, claw));
    }

    private static AnimationClip<RiftWeaverModel.Bone> collapse() {
        return new AnimationClip<>(COLLAPSE_END, Map.of(
            BODY, track(COLLAPSE_END, pose(26, 2, .17F, 0), strike(COLLAPSE_CONTACT, -3, -.22F, 0),
                pose(COLLAPSE_CONTACT + 8, -2, -.16F, 0),
                pose(COLLAPSE_CONTACT + RESCUE_TICKS - 4, -1, .03F, 0)),
            LEFT_ARM, pull(-1), RIGHT_ARM, pull(1),
            LEFT_CLAW, grip(-1), RIGHT_CLAW, grip(1)));
    }

    private static KeyframeTrack<BoneTransform> pull(int side) {
        return track(COLLAPSE_END, pose(24, 3, .43F, side * .2F),
            strike(COLLAPSE_CONTACT, -3, -.46F, -side * .25F),
            pose(COLLAPSE_CONTACT + 9, -2, -.23F, -side * .32F),
            pose(COLLAPSE_CONTACT + RESCUE_TICKS, -1, -.34F, -side * .2F));
    }

    private static KeyframeTrack<BoneTransform> grip(int side) {
        return track(COLLAPSE_END, pose(26, 0, .58F, side * .31F),
            strike(COLLAPSE_CONTACT, 0, -.43F, side * .15F),
            pose(COLLAPSE_CONTACT + RESCUE_TICKS, 0, .17F, side * .10F));
    }

    private static KeyframeTrack.Key<BoneTransform> pose(int tick, float y, float pitch, float yaw) {
        return new KeyframeTrack.Key<>(tick, new BoneTransform(0, y, 0, pitch, yaw, 0), Curve.SMOOTHSTEP);
    }

    private static KeyframeTrack.Key<BoneTransform> strike(int tick, float y, float pitch, float yaw) {
        return new KeyframeTrack.Key<>(tick, new BoneTransform(0, y, 0, pitch, yaw, 0), Curve.EASE_IN);
    }

    @SafeVarargs
    private static KeyframeTrack<BoneTransform> track(int duration, KeyframeTrack.Key<BoneTransform>... poses) {
        var keys = new ArrayList<KeyframeTrack.Key<BoneTransform>>(poses.length + 2);
        keys.add(new KeyframeTrack.Key<>(0, BoneTransform.IDENTITY, Curve.LINEAR));
        keys.addAll(List.of(poses));
        keys.add(new KeyframeTrack.Key<>(duration, BoneTransform.IDENTITY, Curve.SMOOTHSTEP));
        return new KeyframeTrack<>(keys, BoneTransform::blend);
    }
}
