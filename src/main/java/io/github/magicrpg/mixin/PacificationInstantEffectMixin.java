package io.github.magicrpg.mixin;

import io.github.magicrpg.item.PacificationPotion;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MobEffect.class, targets = "net.minecraft.world.effect.HealOrHarmMobEffect")
abstract class PacificationInstantEffectMixin {
    // Splash, lingering and consumed potions can apply instant effects without an Applicable event.
    @Inject(method = "applyInstantaneousEffect", at = @At("HEAD"), cancellable = true)
    private void magicrpg$preventInstantHarm(ServerLevel level, Entity source, Entity owner, LivingEntity target,
                                             int amplifier, double potency, CallbackInfo callback) {
        MobEffect effect = (MobEffect) (Object) this;
        if (target instanceof Player player && PacificationPotion.protects(player)
            && effect.getCategory() == MobEffectCategory.HARMFUL) {
            callback.cancel();
        }
    }
}
