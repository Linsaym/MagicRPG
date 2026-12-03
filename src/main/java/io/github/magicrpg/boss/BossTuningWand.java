package io.github.magicrpg.boss;

import io.github.magicrpg.MagicRpg;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundClearDialogPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.Input;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.action.CustomAll;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.dialog.input.TextInput;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.CustomClickActionEvent;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = MagicRpg.ID)
public final class BossTuningWand extends Item {
    private static final Identifier ACTION = MagicRpg.id("tuning_wand");
    private static final int BUTTON_WIDTH = 142;
    private static final int FIELD_LENGTH = 32;

    public BossTuningWand(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target,
                                                   InteractionHand hand) {
        if (!(target instanceof BossMob boss) || !boss.isAlive()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (!canUse(serverPlayer)) {
                serverPlayer.sendOverlayMessage(text("permission"));
                return InteractionResult.FAIL;
            }
            showOverview(serverPlayer, boss);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    @SubscribeEvent
    static void handleAction(CustomClickActionEvent event) {
        if (!event.getIdentifier().equals(ACTION)) {
            return;
        }
        event.setCanceled(true);
        var player = event.getPlayer();
        if (player == null) {
            return;
        }
        if (!canUse(player) || !holdsWand(player)) {
            close(player, "permission");
            return;
        }
        if (!(event.getPayload() instanceof CompoundTag data)) {
            close(player, "unavailable");
            return;
        }
        String panel = data.getStringOr("panel", "");
        if (panel.equals("close")) {
            player.connection.send(ClientboundClearDialogPacket.INSTANCE);
            return;
        }
        var target = data.read("boss", UUIDUtil.CODEC).map(player.level()::getEntity).orElse(null);
        if (!(target instanceof BossMob boss) || !boss.isAlive()
            || !player.isWithinEntityInteractionRange(boss, 1.0)) {
            close(player, "unavailable");
            return;
        }
        String operation = data.getStringOr("operation", "");
        switch (panel) {
            case "overview" -> showOverview(player, boss);
            case "attributes" -> showAttributes(player, boss, operation, data);
            case "export" -> {
                player.connection.send(ClientboundClearDialogPacket.INSTANCE);
                BossTuningExport.export(player, boss);
            }
            default -> {
                var attack = boss.bossFight().attacks().stream()
                    .filter(ability -> ability.id().toString().equals(panel)).findFirst().orElse(null);
                if (attack == null) {
                    showOverview(player, boss);
                } else {
                    showAttack(player, boss, attack, operation, data);
                }
            }
        }
    }

    private static boolean canUse(ServerPlayer player) {
        return player.isAlive() && player.isCreative() && Commands.LEVEL_GAMEMASTERS.check(player.permissions());
    }

    private static boolean holdsWand(ServerPlayer player) {
        var wand = MagicRpg.TUNING_WAND.get();
        return player.getMainHandItem().is(wand) || player.getOffhandItem().is(wand);
    }

    private static void close(ServerPlayer player, String message) {
        player.connection.send(ClientboundClearDialogPacket.INSTANCE);
        player.sendOverlayMessage(text(message));
    }

    private static void showOverview(ServerPlayer player, BossMob boss) {
        var buttons = new ArrayList<ActionButton>();
        buttons.add(button(text("attributes"), Optional.empty(), boss, "attributes", "open", List.of()));
        buttons.add(button(text("export"), Optional.empty(), boss, "export", "open", List.of()));
        for (var attack : boss.bossFight().attacks()) {
            buttons.add(button(attackName(attack), Optional.of(Component.literal(attack.id().toString())),
                boss, attack.id().toString(), "open", List.of()));
        }
        var done = button(Component.translatable("gui.done"), Optional.empty(), boss, "close", "open", List.of());
        open(player, text("title", boss.getName()), List.of(), List.of(), buttons, done);
    }

    private static void showAttributes(ServerPlayer player, BossMob boss, String operation, CompoundTag data) {
        var health = boss.getAttribute(Attributes.MAX_HEALTH);
        var armor = boss.getAttribute(Attributes.ARMOR);
        if (health == null || armor == null) {
            close(player, "unavailable");
            return;
        }
        var feedback = editAttributes(boss, health, armor, operation, data);
        var body = new ArrayList<DialogBody>();
        addMessage(body, feedback);
        openForm(player, boss, "attributes", text("form_title", boss.getName(), text("attributes")),
            body, attributeFields(health, armor));
    }

    private static @Nullable Component editAttributes(BossMob boss, AttributeInstance health, AttributeInstance armor,
                                                      String operation, CompoundTag data) {
        if (operation.equals("open")) {
            return null;
        }
        if (!matches(data, attributeFields(health, armor))) {
            return text("changed");
        }
        float oldMaximum = boss.getMaxHealth();
        float oldHealth = boss.getHealth();
        if (operation.equals("reset")) {
            boss.getAttributes().resetBaseValue(Attributes.MAX_HEALTH);
            boss.getAttributes().resetBaseValue(Attributes.ARMOR);
        } else {
            try {
                double maximum = Double.parseDouble(number(data, "health"));
                double protection = Double.parseDouble(number(data, "armor"));
                if (!validAttribute(health, maximum) || !validAttribute(armor, protection)) {
                    return text("invalid_attributes");
                }
                health.setBaseValue(maximum);
                armor.setBaseValue(protection);
            } catch (NumberFormatException invalid) {
                return text("invalid_attributes");
            }
        }
        if (oldMaximum != boss.getMaxHealth()) {
            boss.setHealth(oldHealth / oldMaximum * boss.getMaxHealth());
        }
        return text("saved");
    }

    private static List<Field> attributeFields(AttributeInstance health, AttributeInstance armor) {
        return List.of(new Field("health", text("health"), Double.toString(health.getBaseValue())),
            new Field("armor", text("armor"), Double.toString(armor.getBaseValue())));
    }

    private static boolean validAttribute(AttributeInstance attribute, double value) {
        return Double.isFinite(value) && attribute.getAttribute().value().sanitizeValue(value) == value;
    }

    private static void showAttack(ServerPlayer player, BossMob boss, BossAbility<?> attack, String operation,
                                   CompoundTag data) {
        var fight = boss.bossFight();
        var feedback = editAttack(fight, attack, operation, data);
        var body = new ArrayList<DialogBody>();
        addMessage(body, feedback);
        addMessage(body, attack.attackDamage().hint());
        if (boss.isAwakened() && !attack.periodic()) {
            addMessage(body, text("effective_interval", fight.attackInterval(attack)));
        }
        openForm(player, boss, attack.id().toString(), text("form_title", boss.getName(), attackName(attack)),
            body, attackFields(fight, attack));
    }

    private static @Nullable Component editAttack(BossFight<?> fight, BossAbility<?> attack,
                                                  String operation, CompoundTag data) {
        if (operation.equals("open")) {
            return null;
        }
        if (!matches(data, attackFields(fight, attack))) {
            return text("changed");
        }
        if (operation.equals("reset")) {
            fight.tuneAttack(attack.id(), Optional.empty(), Optional.empty());
            return text("saved");
        }
        try {
            String damage = number(data, "damage");
            String interval = number(data, "interval");
            var amount = damage.isEmpty() ? Optional.<Float>empty() : Optional.of(Float.parseFloat(damage));
            int ticks = Integer.parseInt(interval);
            if (fight.tuneAttack(attack.id(), amount, Optional.of(ticks))) {
                return text("saved");
            }
        } catch (NumberFormatException invalid) {
            return text("invalid_attack", attack.periodic() ? 1 : 0);
        }
        return text("invalid_attack", attack.periodic() ? 1 : 0);
    }

    private static List<Field> attackFields(BossFight<?> fight, BossAbility<?> attack) {
        return List.of(new Field("damage", text("damage"), fight.attackDamage(attack).map(Object::toString).orElse("")),
            new Field("interval", text(attack.periodic() ? "period" : "cooldown"),
                Integer.toString(fight.baseInterval(attack))));
    }

    private static boolean matches(CompoundTag data, List<Field> fields) {
        var baseline = data.getCompoundOrEmpty("baseline");
        return fields.stream().allMatch(field -> baseline.getString(field.key()).filter(field.value()::equals).isPresent());
    }

    private static String number(CompoundTag data, String key) {
        var value = data.getStringOr(key, "");
        if (value.length() > FIELD_LENGTH) {
            throw new NumberFormatException("Tuning input too long");
        }
        return value.strip().replace(',', '.');
    }

    private static void openForm(ServerPlayer player, BossMob boss, String panel, Component title,
                                 List<DialogBody> body, List<Field> fields) {
        var apply = button(text("apply"), Optional.empty(), boss, panel, "apply", fields);
        var reset = button(text("reset"), Optional.empty(), boss, panel, "reset", fields);
        var back = button(Component.translatable("gui.back"), Optional.empty(), boss, "overview", "open", List.of());
        open(player, title, body, fields, List.of(apply, reset), back);
    }

    private static void open(ServerPlayer player, Component title, List<DialogBody> body, List<Field> fields,
                             List<ActionButton> buttons, ActionButton exit) {
        var inputs = fields.stream().map(field -> new Input(field.key(), new TextInput(
            180, field.label(), true, field.value(), FIELD_LENGTH, Optional.empty()))).toList();
        // Keep the dialog open so the server can replace it or close it with ClearDialog.
        var common = new CommonDialogData(title, Optional.empty(), true, false, DialogAction.NONE,
            body, inputs);
        player.openDialog(Holder.direct(new MultiActionDialog(common, buttons, Optional.of(exit), 2)));
    }

    private static ActionButton button(Component title, Optional<Component> tooltip, BossMob boss, String panel,
                                       String operation, List<Field> fields) {
        var data = new CompoundTag();
        data.store("boss", UUIDUtil.CODEC, boss.getUUID());
        data.putString("panel", panel);
        data.putString("operation", operation);
        if (!fields.isEmpty()) {
            var baseline = new CompoundTag();
            fields.forEach(field -> baseline.putString(field.key(), field.value()));
            data.put("baseline", baseline);
        }
        return new ActionButton(new CommonButtonData(title, tooltip, BUTTON_WIDTH),
            Optional.of(new CustomAll(ACTION, Optional.of(data))));
    }

    private static void addMessage(List<DialogBody> body, @Nullable Component message) {
        if (message != null) {
            body.add(new PlainMessage(message, 284));
        }
    }

    private static Component attackName(BossAbility<?> attack) {
        return Component.translatableWithFallback(attack.id().toLanguageKey("boss_attack"), attack.id().toString());
    }

    private static Component text(String key, Object... arguments) {
        return Component.translatable("gui.magicrpg.tuning_wand." + key, arguments);
    }

    private record Field(String key, Component label, String value) {}
}
