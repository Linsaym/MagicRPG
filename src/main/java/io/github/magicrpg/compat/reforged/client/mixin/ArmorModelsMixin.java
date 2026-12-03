package io.github.magicrpg.compat.reforged.client.mixin;

import io.github.magicrpg.MagicRpg;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thaumcraft.client.render.armor.ArmorKind;
import thaumcraft.client.render.armor.ArmorModels;

@Mixin(value = ArmorModels.class, remap = false)
abstract class ArmorModelsMixin {
    @Shadow
    private static void register(RegisterClientExtensionsEvent event, ArmorKind kind, Item... items) {
        throw new AssertionError();
    }

    @Inject(method = "registerExtensions", at = @At("TAIL"))
    private static void magicrpg$registerReinforcedArmor(RegisterClientExtensionsEvent event, CallbackInfo callback) {
        register(event, ArmorKind.FORTRESS, MagicRpg.REINFORCED_FORTRESS_HELMET.get(),
            MagicRpg.REINFORCED_FORTRESS_CHESTPLATE.get(), MagicRpg.REINFORCED_FORTRESS_LEGGINGS.get());
    }
}
