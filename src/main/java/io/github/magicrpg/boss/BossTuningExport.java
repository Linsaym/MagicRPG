package io.github.magicrpg.boss;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import io.github.magicrpg.MagicRpg;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.neoforged.fml.ModList;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

final class BossTuningExport {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().serializeNulls().create();
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TRANSLATION = "gui.magicrpg.tuning_wand.";

    private BossTuningExport() {}

    static void export(ServerPlayer player, BossMob boss) {
        var type = EntityType.getKey(boss.getType());
        var directory = player.level().getServer().getServerDirectory().toAbsolutePath().normalize()
            .resolve("magicrpg-exports").resolve("boss-tuning");
        var file = directory.resolve(type.getPath().replace('/', '-') + "-" + UUID.randomUUID() + ".json");
        try {
            String json = JSON.toJson(snapshot(boss, type)) + "\n";
            write(file, json);
            var copy = Component.translatable(TRANSLATION + "copy_export")
                .withStyle(style -> style.withUnderlined(true).withClickEvent(new ClickEvent.CopyToClipboard(json)));
            player.sendSystemMessage(Component.translatable(TRANSLATION + "export_saved", file.toString())
                .append(" ").append(copy));
        } catch (IOException | RuntimeException failure) {
            LOGGER.error("Could not export boss tuning to {}", file, failure);
            player.sendSystemMessage(Component.translatable(TRANSLATION + "export_failed"));
        }
    }

    @SuppressWarnings("unchecked")
    private static JsonObject snapshot(BossMob boss, Identifier type) {
        var result = new JsonObject();
        result.addProperty("format_version", 1);
        result.addProperty("magicrpg_version", ModList.get().getModContainerById(MagicRpg.ID).orElseThrow()
            .getModInfo().getVersion().toString());
        result.addProperty("boss", type.toString());
        result.addProperty("awakened", boss.isAwakened());

        var defaults = DefaultAttributes.getSupplier((EntityType<? extends BossMob>) boss.getType());
        var attributes = new JsonObject();
        attributes.add("max_health", values(defaults.getBaseValue(Attributes.MAX_HEALTH),
            boss.getAttributeBaseValue(Attributes.MAX_HEALTH)));
        attributes.add("armor", values(defaults.getBaseValue(Attributes.ARMOR),
            boss.getAttributeBaseValue(Attributes.ARMOR)));
        result.add("attributes", attributes);

        var fight = boss.bossFight();
        var attacks = new JsonObject();
        for (var attack : fight.attacks()) {
            var entry = new JsonObject();
            entry.add("damage", values(attack.attackDamage().amount(), fight.attackDamage(attack).orElse(null)));
            entry.add("interval_ticks", values(attack.cooldown(), fight.baseInterval(attack)));
            entry.addProperty("interval_type", attack.periodic() ? "phase_interval" : "cooldown");
            attacks.add(attack.id().toString(), entry);
        }
        result.add("attacks", attacks);
        return result;
    }

    private static JsonObject values(@Nullable Number original, @Nullable Number current) {
        var values = new JsonObject();
        values.addProperty("original", original);
        values.addProperty("current", current);
        return values;
    }

    private static void write(Path file, String json) throws IOException {
        var directory = Files.createDirectories(file.getParent());
        var temporary = Files.createTempFile(directory, "boss-tuning-", ".tmp");
        try {
            Files.writeString(temporary, json);
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, file);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
