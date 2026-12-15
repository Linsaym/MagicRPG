package io.github.magicrpg.compat.reforged;

import static io.github.magicrpg.compat.reforged.ReforgedIntegration.diary;
import static io.github.magicrpg.compat.reforged.ReforgedIntegration.fieldNotes;
import static io.github.magicrpg.compat.reforged.ReforgedIntegration.page;

import io.github.magicrpg.RiftVault;
import thaumcraft.aspect.Aspect;
import thaumcraft.aspect.AspectList;
import thaumcraft.aspect.AspectSync;

final class RiftVaultMagic {
    private static final String ENTRY = "MAGICRPG_RIFT_VAULT";
    private static final String WEAVER = "MAGICRPG_RIFT_WEAVER";

    private RiftVaultMagic() {}

    static void registerResearch() {
        diary(ENTRY, "minecraft:waxed_oxidized_copper", ReforgedIntegration.FANG_RESEARCH, 7, 5,
            Aspect.EARTH, Aspect.TRAVEL, page(ENTRY, 1), page(ENTRY, 2));
        fieldNotes(WEAVER, RiftVault.THREAD.getId().toString(), ENTRY, 9, 5, page(WEAVER, 1), page(WEAVER, 2));
    }

    static void registerAspects() {
        AspectSync.addRegistrar(registry -> {
            registry.register(RiftVault.THREAD.get(), new AspectList()
                .add(Aspect.TRAP, 6).add(Aspect.TRAVEL, 4).add(Aspect.MAGIC, 2));
            registry.registerEntity(RiftVault.WEAVER.get(), new AspectList()
                .add(Aspect.EARTH, 12).add(Aspect.MECHANISM, 8).add(Aspect.TRAP, 12).add(Aspect.TRAVEL, 6));
        });
    }
}
