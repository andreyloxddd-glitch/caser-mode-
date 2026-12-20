package ru.caser.minecraft;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardCriterion;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public class CaserMod implements ModInitializer {
    public static final String MOD_ID = "caser_minecraft";
    public static final Item CASER = Registry.register(Registries.ITEM,
        Identifier.of(MOD_ID, "caser"), new CaserItem(new Item.Settings().maxCount(1)));
    private static final String BALANCE = "cas_balance";
    private static final String WINS = "cas_wins";
    private static final String FAILS = "cas_fails";

    @Override public void onInitialize() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity player = handler.getPlayer();
            ensureObjectives(server);
            if (!player.getCommandTags().contains("caser_received")) {
                player.giveItemStack(new ItemStack(CASER));
                player.addCommandTag("caser_received");
                player.sendMessage(Text.literal("§d[CASER] §fПредмет «Кейсер» выдан! Используй его, чтобы открыть меню."), false);
            }
        });
        ServerLifecycleEvents.SERVER_STARTED.register(CaserMod::ensureObjectives);
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(literal("caser")
                .then(literal("balance").executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                    p.sendMessage(Text.literal("§dCAS Balance: §f" + getScore(p, BALANCE) + " CAS"), false);
                    return 1;
                }))
                .then(literal("sellall").executes(ctx -> sellAll(ctx.getSource().getPlayerOrThrow())))
                .then(literal("claim").then(argument("reward", StringArgumentType.word())
                    .executes(ctx -> claim(ctx.getSource().getPlayerOrThrow(), StringArgumentType.getString(ctx, "reward")))))
                .then(literal("trial").then(argument("difficulty", StringArgumentType.word())
                    .executes(ctx -> trial(ctx.getSource().getPlayerOrThrow(), StringArgumentType.getString(ctx, "difficulty")))))
                .then(literal("stats").executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                    p.sendMessage(Text.literal("§d[CASER] §fПобеды: §a" + getScore(p, WINS) + " §7| §fНеудачи: §c" + getScore(p, FAILS)), false);
                    return 1;
                }))));
    }

    private static void ensureObjectives(MinecraftServer server) {
        Scoreboard board = server.getScoreboard();
        addObjectiveIfMissing(board, BALANCE, "CAS");
        addObjectiveIfMissing(board, WINS, "CAS Wins");
        addObjectiveIfMissing(board, FAILS, "CAS Fails");
    }
    private static void addObjectiveIfMissing(Scoreboard board, String name, String display) {
        if (board.getNullableObjective(name) == null)
            board.addObjective(name, ScoreboardCriterion.DUMMY, Text.literal(display), ScoreboardCriterion.RenderType.INTEGER, false, null);
    }
    private static int getScore(ServerPlayerEntity p, String name) {
        ensureObjectives(p.getServer());
        Scoreboard b = p.getServer().getScoreboard();
        ScoreboardObjective o = b.getNullableObjective(name);
        return b.getOrCreateScore(p, o).getScore();
    }
    private static void setScore(ServerPlayerEntity p, String name, int value) {
        ensureObjectives(p.getServer());
        Scoreboard b = p.getServer().getScoreboard();
        b.getOrCreateScore(p, b.getNullableObjective(name)).setScore(Math.max(0, value));
    }
    private static void addScore(ServerPlayerEntity p, String name, int amount) { setScore(p, name, getScore(p, name) + amount); }

    private static int sellAll(ServerPlayerEntity p) {
        int earned = 0;
        for (int i = 0; i < p.getInventory().size(); i++) {
            ItemStack stack = p.getInventory().getStack(i);
            int price = priceOf(stack);
            if (price > 0) { earned += price * stack.getCount(); p.getInventory().setStack(i, ItemStack.EMPTY); }
        }
        if (earned > 0) addScore(p, BALANCE, earned);
        p.sendMessage(Text.literal(earned > 0 ? "§d[CASER] §fПродажа завершена: §a+" + earned + " CAS" : "§d[CASER] §fНет предметов, доступных для продажи."), false);
        return earned;
    }
    public static int priceOf(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        return switch (Registries.ITEM.getId(stack.getItem()).toString()) {
            case "minecraft:diamond" -> 100; case "minecraft:emerald" -> 40;
            case "minecraft:netherite_ingot" -> 500; case "minecraft:gold_block" -> 90;
            case "minecraft:ancient_debris" -> 150; case "minecraft:enchanted_golden_apple" -> 350;
            case "minecraft:heart_of_the_sea" -> 200; case "minecraft:iron_ingot" -> 8;
            case "minecraft:gold_ingot" -> 12; case "minecraft:lapis_lazuli" -> 5;
            case "minecraft:redstone" -> 2; case "minecraft:amethyst_shard" -> 15;
            case "minecraft:quartz" -> 4; default -> 0;
        };
    }
    private static int claim(ServerPlayerEntity p, String reward) {
        int cost; ItemStack item;
        switch (reward) {
            case "diamond" -> { cost = 250; item = new ItemStack(net.minecraft.item.Items.DIAMOND, 3); }
            case "apple" -> { cost = 700; item = new ItemStack(net.minecraft.item.Items.ENCHANTED_GOLDEN_APPLE); }
            case "netherite" -> { cost = 1800; item = new ItemStack(net.minecraft.item.Items.NETHERITE_INGOT, 4); }
            case "elytra" -> { cost = 6000; item = new ItemStack(net.minecraft.item.Items.ELYTRA); }
            case "dragon_egg" -> { cost = 12000; item = new ItemStack(net.minecraft.item.Items.DRAGON_EGG); }
            default -> { p.sendMessage(Text.literal("§cНеизвестная награда."), false); return 0; }
        }
        int balance = getScore(p, BALANCE);
        if (balance < cost) { p.sendMessage(Text.literal("§cНедостаточно CAS. Нужно: " + cost + ", у тебя: " + balance), false); return 0; }
        setScore(p, BALANCE, balance - cost);
        if (!p.getInventory().insertStack(item)) p.dropItem(item, false);
        p.sendMessage(Text.literal("§d[CASER] §fПолучено: §e" + item.getName().getString()), false);
        return 1;
    }

    // Результат испытания зависит от уровня опыта игрока, а не от случайного броска.
    private static int trial(ServerPlayerEntity p, String difficulty) {
        int fee, required, reward;
        switch (difficulty.toLowerCase()) {
            case "easy" -> { fee = 50; required = 5; reward = 100; }
            case "normal" -> { fee = 150; required = 15; reward = 350; }
            case "hard" -> { fee = 300; required = 30; reward = 800; }
            default -> { p.sendMessage(Text.literal("§cСложность: easy, normal или hard."), false); return 0; }
        }
        int balance = getScore(p, BALANCE);
        if (balance < fee) { p.sendMessage(Text.literal("§cДля испытания нужно " + fee + " CAS."), false); return 0; }
        setScore(p, BALANCE, balance - fee);
        if (p.experienceLevel >= required) {
            addScore(p, BALANCE, reward); addScore(p, WINS, 1);
            p.sendMessage(Text.literal("§a[CASER] Испытание пройдено! +" + reward + " CAS."), false);
        } else {
            addScore(p, FAILS, 1);
            p.sendMessage(Text.literal("§c[CASER] Испытание не пройдено. Потрачен входной взнос " + fee + " CAS. Требуется " + required + " уровень опыта."), false);
        }
        return 1;
    }
}
