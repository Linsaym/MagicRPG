package io.github.magicrpg.jar;

import com.mojang.logging.LogUtils;
import io.github.magicrpg.ContainmentJars;
import io.github.magicrpg.boss.BossMob;
import io.github.magicrpg.compat.reforged.ContainmentJarMagic;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

public final class ContainmentJarItem extends BlockItem {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final JarSize size;

    public ContainmentJarItem(ContainmentJarBlock block, Properties properties) {
        super(block, properties);
        size = block.size();
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        var stack = context.getItemInHand();
        var contents = stack.get(ContainmentJars.CONTENTS.get());
        if (contents == null) {
            return InteractionResult.PASS;
        }
        var player = context.getPlayer();
        if (context.getLevel() instanceof ServerLevel level && JarLedger.get(level).get(contents.id()) == null) {
            if (player != null) {
                message(player, "empty");
            }
            return InteractionResult.FAIL;
        }
        var result = super.place(context);
        if (result.consumesAction() && player != null && player.hasInfiniteMaterials()) {
            stack.shrink(1);
        }
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        var contents = stack.get(ContainmentJars.CONTENTS.get());
        if (contents != null) {
            tooltip.accept(Component.translatable("item.magicrpg.jar_of_containment.contents", contents.name())
                .withStyle(ChatFormatting.GRAY));
        }
    }

    public static void capture(PlayerInteractEvent.EntityInteract event) {
        var player = event.getEntity();
        var stack = event.getItemStack();
        if (!(stack.getItem() instanceof ContainmentJarItem jar) || stack.has(ContainmentJars.CONTENTS.get())
            || player.isSpectator() || !(event.getTarget() instanceof LivingEntity target)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(player instanceof ServerPlayer serverPlayer) || !target.isAlive()) {
            return;
        }
        var level = serverPlayer.level();
        var entityType = target.getType().builtInRegistryHolder();
        if (target instanceof Player || target instanceof EnderDragon || entityType.is(ContainmentJars.IMMUNE)) {
            message(player, "immune");
            return;
        }
        boolean boss = target instanceof BossMob || entityType.is(Tags.EntityTypes.BOSSES)
            || entityType.is(ContainmentJars.BOSS_TYPES) || ContainmentJarMagic.isBoss(target);
        if (boss != (jar.size == JarSize.BOSS)) {
            message(player, boss ? "needs_boss_jar" : "boss_only");
            return;
        }
        if (target instanceof BossMob awakened && awakened.isAwakened()) {
            message(player, "awakened_immune");
            return;
        }
        if (boss && target.getHealth() * 10.0 >= target.getMaxHealth()) {
            message(player, "boss_health");
            return;
        }

        CompoundTag saved;
        try (var problems = new ProblemReporter.ScopedCollector(LOGGER)) {
            var output = TagValueOutput.createWithContext(problems, level.registryAccess());
            target.saveWithoutId(output);
            if (!problems.isEmpty()) {
                message(player, "capture_failed");
                return;
            }
            saved = output.buildResult();
        } catch (RuntimeException failure) {
            LOGGER.warn("Could not save creature {} for containment", target.getUUID(), failure);
            message(player, "capture_failed");
            return;
        }
        // Only the clicked creature is taken. Riders remain alive in the world.
        saved.remove("Passengers");
        saved.putString("id", EntityType.getKey(target.getType()).toString());
        var id = UUID.randomUUID();
        var filled = stack.copyWithCount(1);
        filled.set(ContainmentJars.CONTENTS.get(), JarContents.of(id, target, saved));
        JarLedger.get(level).put(id, saved);
        if (target instanceof BossMob arenaBoss) {
            arenaBoss.reserveArenaForContainment(level);
        }
        player.setItemInHand(event.getHand(), filled);

        var arm = event.getHand() == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        double yaw = Math.toRadians(player.getYRot());
        double side = arm == HumanoidArm.RIGHT ? -0.23 : 0.23;
        var hand = player.getEyePosition().add(player.getLookAngle().scale(0.65))
            .add(Math.cos(yaw) * side, -0.42, Math.sin(yaw) * side);
        var animation = new JarAnimationPayload(true, boss, target.getId(), target.getUUID(), hand);
        PacketDistributor.sendToPlayersNear(level, null, target.getX(), target.getY(), target.getZ(), 48, animation);
        level.playSound(null, target.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS,
            0.65F, boss ? 0.8F : 1.45F);
        target.ejectPassengers();
        target.stopRiding();
        target.discard();
    }

    static void message(Player player, String key) {
        player.sendOverlayMessage(Component.translatable("message.magicrpg.jar_of_containment." + key));
    }
}
