package io.github.magicrpg.compat.tinkerer.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "thaumictinkerer.research.TtResearchItem", remap = false)
abstract class TtResearchItemMixin {
    @ModifyArg(method = "setPages", at = @At(value = "INVOKE",
        target = "Lthaumcraft/research/ResearchPage;text(Ljava/lang/String;)Lthaumcraft/research/ResearchPage;"))
    private String magicrpg$describeVampirism(String pageKey) {
        return "tc.research_page.TTENCH_VAMPIRISM.1".equals(pageKey) ? "tc.research_page.MAGICRPG_VAMPIRISM.1" : pageKey;
    }
}
