package io.github.magicrpg;

import io.github.magicrpg.compat.reforged.ContainmentJarMagic;
import io.github.magicrpg.jar.ContainmentJarBlock;
import io.github.magicrpg.jar.ContainmentJarEntity;
import io.github.magicrpg.jar.ContainmentJarItem;
import io.github.magicrpg.jar.JarAnimationPayload;
import io.github.magicrpg.jar.JarContents;
import io.github.magicrpg.jar.JarSize;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ContainmentJars {
    public static final TagKey<EntityType<?>> BOSS_TYPES = TagKey.create(Registries.ENTITY_TYPE,
        MagicRpg.id("containment_bosses"));
    public static final TagKey<EntityType<?>> IMMUNE = TagKey.create(Registries.ENTITY_TYPE,
        MagicRpg.id("containment_immune"));
    private static final DeferredRegister.DataComponents COMPONENTS =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MagicRpg.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MagicRpg.ID);
    public static final DeferredBlock<ContainmentJarBlock> BLOCK = block("jar_of_containment", JarSize.REGULAR);
    public static final DeferredBlock<ContainmentJarBlock> BOSS_BLOCK = block("boss_jar_of_containment", JarSize.BOSS);
    public static final DeferredItem<ContainmentJarItem> ITEM = item(BLOCK);
    public static final DeferredItem<ContainmentJarItem> BOSS_ITEM = item(BOSS_BLOCK);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<JarContents>> CONTENTS =
        COMPONENTS.registerComponentType("jar_contents", builder -> builder.persistent(JarContents.CODEC)
            .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(JarContents.CODEC)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ContainmentJarEntity>> BLOCK_ENTITY =
        BLOCK_ENTITIES.register("jar_of_containment", () ->
            new BlockEntityType<>(ContainmentJarEntity::new, BLOCK.get(), BOSS_BLOCK.get()));

    private ContainmentJars() {}

    private static DeferredBlock<ContainmentJarBlock> block(String name, JarSize size) {
        return MagicRpg.BLOCKS.registerBlock(name, properties -> new ContainmentJarBlock(properties, size),
            () -> BlockBehaviour.Properties.of().strength(0.4F).sound(SoundType.GLASS).noOcclusion()
                .pushReaction(PushReaction.IMMOVEABLE).noLootTable());
    }

    private static DeferredItem<ContainmentJarItem> item(DeferredBlock<ContainmentJarBlock> block) {
        return MagicRpg.ITEMS.registerItem(block.getId().getPath(),
            properties -> new ContainmentJarItem(block.get(), properties.useBlockDescriptionPrefix().stacksTo(1)));
    }

    static void register(IEventBus bus) {
        COMPONENTS.register(bus);
        BLOCK_ENTITIES.register(bus);
        bus.addListener(JarAnimationPayload::register);
        NeoForge.EVENT_BUS.addListener(ContainmentJarItem::capture);
        NeoForge.EVENT_BUS.addListener(ContainmentJarMagic::useWand);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ContainmentJarBlock::onAttack);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ContainmentJarBlock::onBreak);
    }
}
