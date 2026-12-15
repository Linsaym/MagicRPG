package io.github.magicrpg.compat.reforged;

import static io.github.magicrpg.compat.reforged.ReforgedIntegration.BEASTS_CATEGORY;
import static io.github.magicrpg.compat.reforged.ReforgedIntegration.page;

import com.mojang.serialization.Codec;
import io.github.magicrpg.Goldenwood;
import io.github.magicrpg.IronWastelands;
import io.github.magicrpg.MagicRpg;
import io.github.magicrpg.RiftVault;
import io.github.magicrpg.StormReefs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import thaumcraft.aspect.Aspect;
import thaumcraft.aspect.AspectList;
import thaumcraft.aspect.AspectSync;
import thaumcraft.crafting.ShapelessArcaneRecipe;
import thaumcraft.crafting.TcIngredient;
import thaumcraft.crafting.TcRecipes;
import thaumcraft.crafting.TcStack;
import thaumcraft.research.ResearchItem;
import thaumcraft.research.ResearchManager;
import thaumcraft.research.ResearchPage;

public final class PacificationResearch {
    private static final String INTRO = "MAGICRPG_WHY";
    private static final String FINAL = "MAGICRPG_PACIFICATION";
    private static final String TROPHY_REQUIREMENT = "MAGICRPG_PACIFICATION_TROPHIES";
    public static final String CHECKLIST_PAGE = "tc.research_page." + INTRO + ".2";

    // Keep this order for existing saves. Each trophy occupies one bit in the player's progress.
    public static final List<DeferredItem<?>> TROPHIES = List.of(
        Goldenwood.HEART, MagicRpg.OATH_CORE, IronWastelands.MERIDIAN_CORE, StormReefs.REEFHEART, RiftVault.THREAD);
    private static final int ALL_TROPHIES = (1 << TROPHIES.size()) - 1;
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MagicRpg.ID);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> COLLECTED =
        ATTACHMENTS.register("pacification_trophies", () -> AttachmentType.builder(() -> 0)
            .serialize(Codec.INT.fieldOf("collected")).copyOnDeath()
            .sync((holder, viewer) -> holder == viewer, ByteBufCodecs.VAR_INT).build());

    private PacificationResearch() {}

    public static void register(IEventBus bus) {
        ATTACHMENTS.register(bus);
        NeoForge.EVENT_BUS.addListener(PacificationResearch::trackTrophies);
    }

    static void registerResearchAndRecipe() {
        String recipe = MagicRpg.PACIFICATION_POTION.getId().toString();
        TcStack potion = TcStack.of(recipe);
        var ingredients = new ArrayList<TcIngredient>();
        ingredients.add(TcIngredient.item("minecraft:glass_bottle"));
        for (var trophy : TROPHIES) {
            ingredients.add(TcIngredient.item(trophy.getId().toString()));
        }
        TcRecipes.register(new ShapelessArcaneRecipe(recipe, FINAL, potion,
            new AspectList().add(Aspect.ORDER, 32).add(Aspect.WATER, 24), ingredients));

        new ResearchItem(INTRO, BEASTS_CATEGORY, new AspectList(), -3, 0, 1, TcStack.of("minecraft:writable_book"))
            .setAutoUnlock().setRound().setSpecial()
            .setPages(page(INTRO, 1), ResearchPage.text(CHECKLIST_PAGE))
            .registerResearchItem();

        new ResearchItem(TROPHY_REQUIREMENT, BEASTS_CATEGORY).registerResearchItem();
        new ResearchItem(FINAL, BEASTS_CATEGORY, new AspectList(), -3, 2, 1, potion)
            .setParents(INTRO).setParentsHidden(TROPHY_REQUIREMENT).setRound().setSpecial()
            .setPages(page(FINAL, 1), ResearchPage.arcane(recipe))
            .registerResearchItem();
    }

    static void registerAspects() {
        AspectSync.addRegistrar(registry -> registry.register(MagicRpg.PACIFICATION_POTION.get(), new AspectList()
            .add(Aspect.HEAL, 16).add(Aspect.MIND, 12).add(Aspect.ORDER, 8)));
    }

    public static int collectedTrophies(Player player) {
        Integer collected = player.getExistingDataOrNull(COLLECTED);
        return collected == null ? 0 : collected;
    }

    private static void trackTrophies(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0
            || ResearchManager.isComplete(player, FINAL)) {
            return;
        }
        int previous = collectedTrophies(player);
        int collected = previous;
        for (int index = 0; index < TROPHIES.size(); index++) {
            int flag = 1 << index;
            var trophy = TROPHIES.get(index).get();
            if ((collected & flag) == 0 && player.getInventory().contains(stack -> stack.is(trophy))) {
                collected |= flag;
            }
        }
        if (collected != previous) {
            player.setData(COLLECTED, collected);
        }
        if (collected == ALL_TROPHIES) {
            ResearchManager.complete(player, TROPHY_REQUIREMENT, false);
            if (ResearchManager.hasRequisites(player, FINAL)) {
                ResearchManager.complete(player, FINAL);
            }
        }
    }
}
