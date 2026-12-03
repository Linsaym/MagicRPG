package io.github.magicrpg.client;

import io.github.magicrpg.MagicRpg;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = MagicRpg.ID, value = Dist.CLIENT)
public final class ArmorHud {
    private static final Identifier FULL_ARMOR = Identifier.withDefaultNamespace("hud/armor_full");
    private static final int NETHERITE_TINT = 0xFFAD9F99;
    private static final int POINTS_PER_LAYER = 20;
    private static final int ICON_SIZE = 9;
    private static final int ICON_SPACING = 8;

    private ArmorHud() {}

    @SubscribeEvent
    public static void extractExtraArmor(RenderGuiLayerEvent.Post event) {
        if (!VanillaGuiLayers.ARMOR_LEVEL.equals(event.getName())) {
            return;
        }

        var minecraft = Minecraft.getInstance();
        var hud = minecraft.gui.hud;
        // The layer event also fires when the vanilla armor layer is hidden.
        if (hud.isHidden() || minecraft.gameMode == null || !minecraft.gameMode.canHurtPlayer()
            || !(minecraft.getCameraEntity() instanceof Player player)) {
            return;
        }

        int extraArmor = Math.min(player.getArmorValue() - POINTS_PER_LAYER, POINTS_PER_LAYER);
        if (extraArmor <= 0) {
            return;
        }

        var graphics = event.getGuiGraphics();
        int x = graphics.guiWidth() / 2 - 91;
        // Vanilla advances leftHeight by 10 after drawing its armor row.
        int y = graphics.guiHeight() - hud.leftHeight + 10;
        for (int icon = 0; icon < extraArmor / 2; icon++) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, FULL_ARMOR, x, y, ICON_SIZE, ICON_SIZE, NETHERITE_TINT);
            x += ICON_SPACING;
        }
        if (extraArmor % 2 == 1) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, FULL_ARMOR, ICON_SIZE, ICON_SIZE,
                0, 0, x, y, ICON_SPACING / 2, ICON_SIZE, NETHERITE_TINT);
        }
    }
}
