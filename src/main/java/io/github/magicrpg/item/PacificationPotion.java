package io.github.magicrpg.item;

import com.mojang.serialization.Codec;
import io.github.magicrpg.MagicRpg;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.UseRemainder;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class PacificationPotion extends Item {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MagicRpg.ID);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> PACIFIED =
        ATTACHMENTS.register("pacified", () -> AttachmentType.builder(() -> false)
            .serialize(Codec.BOOL.fieldOf("pacified")).copyOnDeath()
            .sync((holder, viewer) -> holder == viewer, ByteBufCodecs.BOOL).build());

    public PacificationPotion(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE).component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK)
            .component(DataComponents.USE_REMAINDER, new UseRemainder(new ItemStackTemplate(Items.GLASS_BOTTLE))));
    }

    public static void register(IEventBus bus) {
        ATTACHMENTS.register(bus);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PacificationPotion::preventHarmfulEffect);
    }

    public static boolean protects(Player player) {
        return Boolean.TRUE.equals(player.getExistingDataOrNull(PACIFIED));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer player && !protects(player)) {
            player.setData(PACIFIED, true);
            for (MobEffectInstance effect : List.copyOf(player.getActiveEffects())) {
                if (isHarmful(effect)) {
                    player.removeEffect(effect.getEffect());
                }
            }
            AmberBinding.release(player);
        }
        return super.finishUsingItem(stack, level, entity);
    }

    private static void preventHarmfulEffect(MobEffectEvent.Applicable event) {
        if (event.getEntity() instanceof Player player && protects(player) && isHarmful(event.getEffectInstance())) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    private static boolean isHarmful(MobEffectInstance effect) {
        return effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL;
    }
}
