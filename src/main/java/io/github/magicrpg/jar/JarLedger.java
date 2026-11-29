package io.github.magicrpg.jar;

import com.mojang.serialization.Codec;
import io.github.magicrpg.MagicRpg;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

final class JarLedger extends SavedData {
    private static final SavedDataType<JarLedger> TYPE = new SavedDataType<>(
        MagicRpg.id("contained_entities"), () -> new JarLedger(Map.of()),
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, CompoundTag.CODEC).fieldOf("entities")
            .xmap(JarLedger::new, ledger -> ledger.entities).codec());

    // Jars carry a reference. Even copied items and blocks can only claim the saved creature once.
    private final Map<UUID, CompoundTag> entities;

    private JarLedger(Map<UUID, CompoundTag> entities) {
        this.entities = new HashMap<>(entities);
    }

    static JarLedger get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    void put(UUID id, CompoundTag entity) {
        entities.put(id, entity);
        setDirty();
    }

    @Nullable CompoundTag get(UUID id) {
        return entities.get(id);
    }

    void remove(UUID id) {
        entities.remove(id);
        setDirty();
    }
}
