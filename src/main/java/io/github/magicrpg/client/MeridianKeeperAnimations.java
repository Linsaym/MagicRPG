package io.github.magicrpg.client;

import static io.github.magicrpg.client.MeridianKeeperModel.Bone.BODY;
import static io.github.magicrpg.client.MeridianKeeperModel.Bone.GAUNTLET;
import static io.github.magicrpg.client.MeridianKeeperModel.Bone.NEEDLE;
import static io.github.magicrpg.client.MeridianKeeperModel.Bone.RAM;
import static io.github.magicrpg.entity.MeridianKeeperFight.ECLIPSE_CLIP;
import static io.github.magicrpg.entity.MeridianKeeperFight.ECLIPSE_DURATION;
import static io.github.magicrpg.entity.MeridianKeeperFight.ECLIPSE_FIRST;
import static io.github.magicrpg.entity.MeridianKeeperFight.ECLIPSE_SECOND;
import static io.github.magicrpg.entity.MeridianKeeperFight.LAST_HOUR_CLIP;
import static io.github.magicrpg.entity.MeridianKeeperFight.LAST_HOUR_CONTACT;
import static io.github.magicrpg.entity.MeridianKeeperFight.LAST_HOUR_DURATION;
import static io.github.magicrpg.entity.MeridianKeeperFight.LAST_HOUR_FLIGHT_END;
import static io.github.magicrpg.entity.MeridianKeeperFight.LINE_CLIP;
import static io.github.magicrpg.entity.MeridianKeeperFight.LINE_CONTACT;
import static io.github.magicrpg.entity.MeridianKeeperFight.LINE_DURATION;
import static io.github.magicrpg.entity.MeridianKeeperFight.OPEN_CORE_CLIP;
import static io.github.magicrpg.entity.MeridianKeeperFight.OPEN_CORE_DURATION;
import static io.github.magicrpg.entity.MeridianKeeperFight.RAM_CLIP;
import static io.github.magicrpg.entity.MeridianKeeperFight.RAM_CONTACT;
import static io.github.magicrpg.entity.MeridianKeeperFight.RAM_DURATION;

import io.github.magicrpg.boss.animation.AnimationClip;
import io.github.magicrpg.boss.animation.BoneTransform;
import io.github.magicrpg.boss.animation.Curve;
import io.github.magicrpg.boss.animation.KeyframeTrack;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class MeridianKeeperAnimations {
    static final Map<Integer, AnimationClip<MeridianKeeperModel.Bone>> CLIPS = Map.of(
        RAM_CLIP, ram(), LINE_CLIP, noon(), ECLIPSE_CLIP, eclipse(), LAST_HOUR_CLIP, lastHour(),
        OPEN_CORE_CLIP, openCore());

    private MeridianKeeperAnimations() {}

    private static AnimationClip<MeridianKeeperModel.Bone> ram() {
        return new AnimationClip<>(RAM_DURATION, Map.of(
            BODY, track(RAM_DURATION,
                pose(RAM_CONTACT - 6, -1, -.12F, -.18F, .08F),
                strike(RAM_CONTACT, 1.1F, .23F, .26F, -.06F),
                pose(RAM_CONTACT + 6, 1, .18F, .21F, -.03F)),
            RAM, track(RAM_DURATION,
                pose(RAM_CONTACT - 5, -2, -.46F, -.28F, .18F),
                strike(RAM_CONTACT, 0, -1.46F, .2F, -.09F),
                pose(RAM_CONTACT + 7, 0, -1.27F, .18F, 0)),
            GAUNTLET, track(RAM_DURATION,
                pose(RAM_CONTACT - 4, 0, -.6F, 0, -.25F),
                strike(RAM_CONTACT, 0, .32F, 0, -.19F)),
            NEEDLE, track(RAM_DURATION, hand(RAM_CONTACT - 4, -.95F), hand(RAM_CONTACT + 3, -.66F))));
    }

    private static AnimationClip<MeridianKeeperModel.Bone> noon() {
        return new AnimationClip<>(LINE_DURATION, Map.of(
            BODY, track(LINE_DURATION,
                pose(LINE_CONTACT - 4, -1.5F, -.09F, 0, 0),
                strike(LINE_CONTACT, .3F, .1F, 0, 0),
                pose(LINE_CONTACT + 7, 0, .06F, 0, 0)),
            RAM, flareArm(LINE_CONTACT, LINE_DURATION, 1),
            GAUNTLET, flareArm(LINE_CONTACT, LINE_DURATION, -1),
            NEEDLE, track(LINE_DURATION, hand(15, -.96F),
                hand(LINE_CONTACT - 3, -1.12F), hand(LINE_CONTACT + 5, -.9F))));
    }

    private static AnimationClip<MeridianKeeperModel.Bone> eclipse() {
        return new AnimationClip<>(ECLIPSE_DURATION, Map.of(
            BODY, track(ECLIPSE_DURATION,
                pose(ECLIPSE_FIRST - 7, -1.8F, -.11F, -.05F, .04F),
                strike(ECLIPSE_FIRST, .4F, .18F, 0, 0),
                pose(ECLIPSE_SECOND - 10, -1.6F, -.1F, .05F, -.04F),
                strike(ECLIPSE_SECOND, .7F, .19F, 0, 0),
                pose(ECLIPSE_DURATION - 9, .4F, .12F, 0, 0)),
            RAM, eclipseArm(1),
            GAUNTLET, eclipseArm(-1),
            NEEDLE, track(ECLIPSE_DURATION, hand(15, -1.2F), hand(ECLIPSE_FIRST, -1.44F),
                hand(ECLIPSE_SECOND - 13, 1.2F), hand(ECLIPSE_SECOND, 1.8F), hand(ECLIPSE_DURATION - 8, 1.8F))));
    }

    private static AnimationClip<MeridianKeeperModel.Bone> lastHour() {
        return new AnimationClip<>(LAST_HOUR_DURATION, Map.of(
            BODY, track(LAST_HOUR_DURATION,
                pose(16, -1.5F, -.14F, 0, 0),
                pose(LAST_HOUR_CONTACT - 6, -2.7F, -.23F, 0, 0),
                strike(LAST_HOUR_CONTACT, .7F, .42F, 0, 0),
                pose(LAST_HOUR_FLIGHT_END, .7F, .42F, 0, 0),
                pose(LAST_HOUR_FLIGHT_END + 8, .2F, .12F, 0, 0)),
            RAM, lastHourArm(1),
            GAUNTLET, lastHourArm(-1),
            NEEDLE, track(LAST_HOUR_DURATION,
                hand(16, -.32F), hand(50, -1.23F),
                hand(LAST_HOUR_CONTACT - 6, -2.7F),
                strike(LAST_HOUR_CONTACT, 0, 0, 0, -3.05F),
                hand(LAST_HOUR_FLIGHT_END, -3.05F))));
    }

    private static KeyframeTrack<BoneTransform> lastHourArm(int side) {
        return track(LAST_HOUR_DURATION,
            pose(16, -1.2F, -1.05F, 0, side * .3F),
            pose(LAST_HOUR_CONTACT - 6, -2.4F, -1.37F, 0, side * .45F),
            strike(LAST_HOUR_CONTACT, .4F, -1.12F, 0, side * .22F),
            pose(LAST_HOUR_FLIGHT_END, .4F, -1.12F, 0, side * .22F),
            pose(LAST_HOUR_FLIGHT_END + 8, 0, -.36F, 0, side * .33F));
    }

    private static AnimationClip<MeridianKeeperModel.Bone> openCore() {
        return new AnimationClip<>(OPEN_CORE_DURATION, Map.of(
            BODY, track(OPEN_CORE_DURATION, strike(3, 1.2F, .22F, 0, 0), pose(15, 1, .2F, 0, 0)),
            RAM, openCoreArm(1),
            GAUNTLET, openCoreArm(-1),
            NEEDLE, track(OPEN_CORE_DURATION, hand(3, 1.7F), hand(15, 1.7F))));
    }

    private static KeyframeTrack<BoneTransform> openCoreArm(int side) {
        return track(OPEN_CORE_DURATION, strike(3, 1, -.16F, 0, side * .76F),
            pose(15, 1, -.16F, 0, side * .76F));
    }

    private static KeyframeTrack<BoneTransform> flareArm(int contact, int duration, int side) {
        return track(duration,
            pose(contact - 4, -1, -.6F, 0, side * .35F),
            strike(contact, 0, -.3F, 0, side * .55F),
            pose(contact + 6, 0, -.24F, 0, side * .4F));
    }

    private static KeyframeTrack<BoneTransform> eclipseArm(int side) {
        return track(ECLIPSE_DURATION,
            pose(ECLIPSE_FIRST - 7, -2.1F, -.85F, 0, side * .54F),
            strike(ECLIPSE_FIRST, .2F, -.4F, 0, side * .7F),
            pose(ECLIPSE_SECOND - 8, -1.5F, -.77F, 0, side * .57F),
            strike(ECLIPSE_SECOND, .3F, -.52F, 0, side * .73F),
            pose(ECLIPSE_DURATION - 10, 0, -.25F, 0, side * .33F));
    }

    private static KeyframeTrack.Key<BoneTransform> hand(int tick, float roll) {
        return pose(tick, 0, 0, 0, roll);
    }

    private static KeyframeTrack.Key<BoneTransform> pose(int tick, float y, float pitch, float yaw, float roll) {
        return new KeyframeTrack.Key<>(tick, new BoneTransform(0, y, 0, pitch, yaw, roll), Curve.SMOOTHSTEP);
    }

    private static KeyframeTrack.Key<BoneTransform> strike(int tick, float y, float pitch, float yaw, float roll) {
        return new KeyframeTrack.Key<>(tick, new BoneTransform(0, y, 0, pitch, yaw, roll), Curve.EASE_IN);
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
