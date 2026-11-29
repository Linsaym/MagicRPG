package io.github.magicrpg.jar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

public record JarContents(UUID id, EntityType<?> type, Optional<Component> customName, CompoundTag appearance) {
    public static final Codec<JarContents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        UUIDUtil.CODEC.fieldOf("id").forGetter(JarContents::id),
        EntityType.CODEC.fieldOf("type").forGetter(JarContents::type),
        ComponentSerialization.CODEC.optionalFieldOf("name").forGetter(JarContents::customName),
        CompoundTag.CODEC.fieldOf("appearance").forGetter(JarContents::appearance)
    ).apply(instance, JarContents::new));

    private static final List<String> APPEARANCE_FIELDS = List.of(
        "Age", "IsBaby", "Baby", "variant", "Variant", "Type", "Profession", "VillagerData",
        "Color", "CollarColor", "Sheared", "Saddle", "DecorItem", "Size", "size", "PuffState",
        "IsChickenJockey", "IsLeftHanded", "LeftHanded", "Horns", "HasLeftHorn", "HasRightHorn",
        "MainGene", "HiddenGene", "Skin", "Pose", "Small", "ShowArms", "NoBasePlate", "NoGravity",
        "carried_block_state", "RabbitType", "equipment", "ArmorItems", "HandItems", "body_armor_item"
    );

    static JarContents of(UUID id, LivingEntity entity, CompoundTag saved) {
        var appearance = new CompoundTag();
        for (String field : APPEARANCE_FIELDS) {
            var value = saved.get(field);
            if (value != null && value.sizeInBytes() <= 24_000) {
                appearance.put(field, value.copy());
            }
        }
        return new JarContents(id, entity.getType(), Optional.ofNullable(entity.getCustomName()), appearance);
    }

    public Component name() {
        return customName.orElseGet(type::getDescription);
    }
}
