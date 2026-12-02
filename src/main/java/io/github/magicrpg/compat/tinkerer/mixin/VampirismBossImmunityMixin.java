package io.github.magicrpg.compat.tinkerer.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.magicrpg.boss.BossMob;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Pseudo
@Mixin(targets = "thaumictinkerer.enchanting.TtEnchantmentEvents", remap = false)
abstract class VampirismBossImmunityMixin {
    @ModifyExpressionValue(
        method = "modifyDamage",
        slice = @Slice(from = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
            target = "Lthaumictinkerer/enchanting/TtEnchantments;VAMPIRISM:Lnet/minecraft/resources/ResourceKey;")),
        at = @At(value = "INVOKE", ordinal = 0, target = "Lthaumictinkerer/enchanting/TtEnchantments;level"
            + "(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/resources/ResourceKey;)I"))
    private static int magicrpg$ignoreVampirismAgainstBosses(int level, LivingEntity attacker,
                                                           LivingEntity target, float damage) {
        return target instanceof BossMob ? 0 : level;
    }
}
