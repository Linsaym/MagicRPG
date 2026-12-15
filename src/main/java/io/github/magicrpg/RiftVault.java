package io.github.magicrpg;

import io.github.magicrpg.entity.RiftWeaver;
import io.github.magicrpg.world.LinkedPortalBlock;
import io.github.magicrpg.world.PortalRoute;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class RiftVault {
    public static final DeferredItem<Item> THREAD = MagicRpg.ITEMS.registerSimpleItem("rift_thread");

    public static final DeferredBlock<LinkedPortalBlock> PORTAL = MagicRpg.BLOCKS.registerBlock("rift_vault_portal",
        properties -> new LinkedPortalBlock(properties, PortalRoute.RIFT_VAULT),
        properties -> properties.noCollision().noOcclusion().instabreak().noLootTable().lightLevel(state -> 12));

    public static final DeferredHolder<EntityType<?>, EntityType<RiftWeaver>> WEAVER = MagicRpg.ENTITIES.register(
        "rift_weaver", id -> EntityType.Builder.of(RiftWeaver::new, MobCategory.MONSTER)
            .sized(3.6F, 2.8F).eyeHeight(1.55F).clientTrackingRange(10).updateInterval(2).notInPeaceful()
            .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    private RiftVault() {}

    public static void register(IEventBus bus) {
        bus.addListener(RiftVault::registerAttributes);
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(WEAVER.get(), RiftWeaver.attributes().build());
    }
}
