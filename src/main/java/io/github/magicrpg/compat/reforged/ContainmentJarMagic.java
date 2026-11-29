package io.github.magicrpg.compat.reforged;

import io.github.magicrpg.ContainmentJars;
import io.github.magicrpg.jar.ContainmentJarBlock;
import io.github.magicrpg.jar.ContainmentJarEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import thaumcraft.aspect.Aspect;
import thaumcraft.aspect.AspectList;
import thaumcraft.aspect.AspectSync;
import thaumcraft.crafting.CraftingRecipeRef;
import thaumcraft.crafting.TcRecipes;
import thaumcraft.crafting.TcStack;
import thaumcraft.entity.boss.CultistPortal;
import thaumcraft.entity.boss.TaintacleGiant;
import thaumcraft.entity.boss.ThaumcraftBoss;
import thaumcraft.research.ResearchPage;
import thaumcraft.wand.Wands;

public final class ContainmentJarMagic {
    private static final String RESEARCH = "MAGICRPG_JAR_OF_CONTAINMENT";
    private static final String BOSS_RESEARCH = "MAGICRPG_BOSS_JAR_OF_CONTAINMENT";

    private ContainmentJarMagic() {}

    public static boolean isBoss(LivingEntity entity) {
        return entity instanceof ThaumcraftBoss || entity instanceof TaintacleGiant || entity instanceof CultistPortal;
    }

    static void registerResearch() {
        var id = ContainmentJars.ITEM.getId();
        TcRecipes.register(new CraftingRecipeRef(id.toString(), RESEARCH, id, TcStack.of(id.toString())));
        ReforgedIntegration.diary(RESEARCH, id.toString(), ReforgedIntegration.INVENTORY_SCANNING_RESEARCH, -2, 2,
            Aspect.TRAP, Aspect.CRYSTAL, ReforgedIntegration.page(RESEARCH, 1),
            ReforgedIntegration.page(RESEARCH, 2), ResearchPage.crafting(id.toString()));
        var bossJar = ContainmentJars.BOSS_ITEM.getId();
        TcRecipes.register(new CraftingRecipeRef(bossJar.toString(), BOSS_RESEARCH, bossJar, TcStack.of(bossJar.toString())));
        ReforgedIntegration.diary(BOSS_RESEARCH, bossJar.toString(), RESEARCH, -2, 4, Aspect.TRAP, Aspect.MAGIC,
            ReforgedIntegration.page(BOSS_RESEARCH, 1), ReforgedIntegration.page(BOSS_RESEARCH, 2),
            ResearchPage.crafting(bossJar.toString()));
    }

    static void registerAspects() {
        AspectSync.addRegistrar(registry -> {
            registry.register(ContainmentJars.ITEM.get(),
                new AspectList().add(Aspect.TRAP, 3).add(Aspect.CRYSTAL, 4).add(Aspect.TREE, 2));
            registry.register(ContainmentJars.BOSS_ITEM.get(),
                new AspectList().add(Aspect.TRAP, 6).add(Aspect.CRYSTAL, 4).add(Aspect.MAGIC, 8).add(Aspect.LIGHT, 4));
        });
    }

    public static void useWand(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        var stack = event.getItemStack();
        var level = event.getLevel();
        var pos = event.getPos();
        if (player.isSpectator() || !player.isShiftKeyDown()
            || !(level.getBlockState(pos).getBlock() instanceof ContainmentJarBlock)
            || !Wands.isWand(stack) || !level.mayInteract(player, pos)
            || !player.mayUseItemAt(pos, event.getFace(), stack)) {
            return;
        }
        event.setCanceled(true);
        if (level instanceof ServerLevel serverLevel && level.getBlockEntity(pos) instanceof ContainmentJarEntity jar) {
            event.setCancellationResult(jar.release(serverLevel, player) ? InteractionResult.SUCCESS : InteractionResult.FAIL);
        } else {
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
}
