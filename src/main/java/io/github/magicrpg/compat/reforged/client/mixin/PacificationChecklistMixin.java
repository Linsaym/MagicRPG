package io.github.magicrpg.compat.reforged.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.magicrpg.compat.reforged.PacificationResearch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import thaumcraft.client.research.ResearchPageScreen;

@Mixin(value = ResearchPageScreen.class, remap = false)
abstract class PacificationChecklistMixin {
    @WrapOperation(method = "buildPages", at = @At(value = "INVOKE",
        target = "Lthaumcraft/client/research/PageRenderer;lang(Ljava/lang/String;)Ljava/lang/String;"))
    private static String magicrpg$showCollectedTrophies(String key, Operation<String> original) {
        String text = original.call(key);
        var player = Minecraft.getInstance().player;
        if (!PacificationResearch.CHECKLIST_PAGE.equals(key) || player == null) {
            return text;
        }
        int collected = PacificationResearch.collectedTrophies(player);
        var checklist = new StringBuilder(text);
        var trophies = PacificationResearch.TROPHIES;
        for (int index = 0; index < trophies.size(); index++) {
            String pattern = (collected & (1 << index)) != 0
                ? "tc.research_checklist.magicrpg.collected" : "tc.research_checklist.magicrpg.missing";
            String trophy = trophies.get(index).toStack().getHoverName().getString();
            checklist.append("<BR>").append(I18n.get(pattern, trophy));
        }
        return checklist.toString();
    }
}
