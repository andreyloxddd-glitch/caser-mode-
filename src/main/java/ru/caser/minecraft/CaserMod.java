package ru.caser.minecraft;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CaserMod implements ModInitializer {
    public static final String MOD_ID = "caser-minecraft";

    public static class PlayerData {
        public int balance = 500;
        public int casesOpened = 0;
        public int totalSpent = 0;
        public String bestDrop = "Пока нет";
    }

    private static final Map<UUID, PlayerData> DATA = new HashMap<>();

    public static PlayerData getData(UUID uuid) {
        return DATA.computeIfAbsent(uuid, k -> new PlayerData());
    }

    @Override
    public void onInitialize() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity player = handler.getPlayer();
            getData(player.getUuid());
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(CommandManager.literal("caser")
                    .then(CommandManager.literal("give")
                            .executes(ctx -> {
                                ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                ItemStack item = new ItemStack(Items.NETHER_STAR);
                                item.set(DataComponentTypes.CUSTOM_NAME,
                                        Text.literal("CASER Терминал").formatted(Formatting.GOLD, Formatting.BOLD));
                                player.getInventory().offerOrDrop(item);
                                player.sendMessage(Text.literal("§6[CASER] §fВам выдан терминал кейсов! Нажмите ПКМ с ним в руке."), false);
                                return 1;
                            }))
                    .then(CommandManager.literal("add")
                            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                                    .executes(ctx -> {
                                        ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                        int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                        PlayerData d = getData(player.getUuid());
                                        d.balance += amount;
                                        player.sendMessage(Text.literal("§6[CASER] §a+" + amount + " CAS§f. Баланс: §e" + d.balance + " CAS"), false);
                                        return 1;
                                    })))
                    .then(CommandManager.literal("sellall")
                            .executes(ctx -> {
                                ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                int earned = sellOres(player);
                                PlayerData d = getData(player.getUuid());
                                if (earned > 0) {
                                    d.balance += earned;
                                    player.sendMessage(Text.literal("§6[CASER] §fПроданы руды на сумму §a+" + earned + " CAS§f! Баланс: §e" + d.balance + " CAS"), false);
                                } else {
                                    player.sendMessage(Text.literal("§6[CASER] §cВ инвентаре нет руд для продажи (уголь, железо, золото, алмазы, изумруды, незерит)."), false);
                                }
                                return 1;
                            }))
                    .then(CommandManager.literal("claim")
                            .then(CommandManager.argument("caseId", StringArgumentType.word())
                                    .then(CommandManager.argument("dropIndex", IntegerArgumentType.integer(0))
                                            .executes(ctx -> {
                                                ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                                String caseId = StringArgumentType.getString(ctx, "caseId");
                                                int dropIndex = IntegerArgumentType.getInteger(ctx, "dropIndex");
                                                CaserCases.CaseDef c = findCase(caseId);
                                                if (c != null && dropIndex >= 0 && dropIndex < c.drops.size()) {
                                                    CaserCases.DropEntry drop = c.drops.get(dropIndex);
                                                    player.getInventory().offerOrDrop(drop.createStack());
                                                    player.sendMessage(Text.literal("§6[CASER] §fВы забрали: §e" + drop.name), false);
                                                }
                                                return 1;
                                            }))))
                    .then(CommandManager.literal("quicksell")
                            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                                    .executes(ctx -> {
                                        ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                        int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                        PlayerData d = getData(player.getUuid());
                                        d.balance += amount;
                                        player.sendMessage(Text.literal("§6[CASER] §fДроп продан за §a+" + amount + " CAS§f! Баланс: §e" + d.balance + " CAS"), false);
                                        return 1;
                                    })))
                    .then(CommandManager.literal("spend")
                            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                                    .then(CommandManager.argument("dropName", StringArgumentType.greedyString())
                                            .executes(ctx -> {
                                                ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                                int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                                String dropName = StringArgumentType.getString(ctx, "dropName");
                                                PlayerData d = getData(player.getUuid());
                                                d.balance = Math.max(0, d.balance - amount);
                                                d.casesOpened++;
                                                d.totalSpent += amount;
                                                d.bestDrop = dropName;
                                                return 1;
                                            }))))
            );
        });
    }

    private static CaserCases.CaseDef findCase(String id) {
        for (CaserCases.CaseDef c : CaserCases.ALL_CASES) {
            if (c.id.equals(id)) return c;
        }
        return null;
    }

    private static int sellOres(ServerPlayerEntity player) {
        Map<Item, Integer> prices = Map.of(
                Items.COAL, 2,
                Items.RAW_IRON, 5,
                Items.IRON_INGOT, 7,
                Items.RAW_GOLD, 10,
                Items.GOLD_INGOT, 15,
                Items.EMERALD, 35,
                Items.DIAMOND, 100,
                Items.ANCIENT_DEBRIS, 500,
                Items.NETHERITE_INGOT, 2000
        );

        int total = 0;
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (!stack.isEmpty() && prices.containsKey(stack.getItem())) {
                total += stack.getCount() * prices.get(stack.getItem());
                player.getInventory().setStack(i, ItemStack.EMPTY);
            }
        }
        return total;
    }
}
