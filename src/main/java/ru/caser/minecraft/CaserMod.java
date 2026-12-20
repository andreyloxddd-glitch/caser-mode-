package ru.caser.minecraft;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.BlockState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.FireballEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

public class CaserMod implements ModInitializer {
    public static final String MOD_ID = "caser-minecraft";

    public static class StoredItem {
        public final String caseId;
        public final int dropIndex;

        public StoredItem(String caseId, int dropIndex) {
            this.caseId = caseId;
            this.dropIndex = dropIndex;
        }

        public CaserCases.DropEntry getDrop() {
            CaserCases.CaseDef c = findCase(caseId);
            if (c != null && dropIndex >= 0 && dropIndex < c.drops.size()) {
                return c.drops.get(dropIndex);
            }
            return null;
        }
    }

    public static class PlayerData {
        public int balance = 1000;
        public int casesOpened = 0;
        public int upgradesDone = 0;
        public int totalSpent = 0;
        public String bestDrop = "Пока нет";
        public final List<StoredItem> inventory = new ArrayList<>();
    }

    private static final Map<UUID, PlayerData> DATA = new HashMap<>();
    private static final Set<UUID> FLIGHT_GRANTED = new HashSet<>();
    private static final Set<UUID> MULTI_BREAKING = new HashSet<>();

    public static PlayerData getData(UUID uuid) {
        return DATA.computeIfAbsent(uuid, k -> new PlayerData());
    }

    @Override
    public void onInitialize() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            getData(handler.getPlayer().getUuid());
        });

        // Массовая добыча: Бур Шахтёра (3x3) и Топор Лесоруба (полная вырубка дерева)
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world.isClient || !(player instanceof ServerPlayerEntity sp)) return;
            if (sp.isSneaking()) return;
            if (MULTI_BREAKING.contains(sp.getUuid())) return;

            ItemStack tool = sp.getMainHandStack();
            String artId = CaserArtifacts.getArtifactId(tool);

            if ("miner_drill".equals(artId)) {
                Direction.Axis axis = getBreakAxis(sp);
                MULTI_BREAKING.add(sp.getUuid());
                try {
                    for (int a = -1; a <= 1; a++) {
                        for (int b = -1; b <= 1; b++) {
                            if (a == 0 && b == 0) continue;
                            BlockPos targetPos = switch (axis) {
                                case Y -> pos.add(a, 0, b);
                                case X -> pos.add(0, a, b);
                                case Z -> pos.add(a, b, 0);
                            };
                            BlockState targetState = world.getBlockState(targetPos);
                            if (!targetState.isAir()
                                    && targetState.getHardness(world, targetPos) >= 0
                                    && tool.isSuitableFor(targetState)) {
                                sp.interactionManager.tryBreakBlock(targetPos);
                            }
                        }
                    }
                } finally {
                    MULTI_BREAKING.remove(sp.getUuid());
                }
            } else if ("lumber_axe".equals(artId) && state.isIn(BlockTags.LOGS)) {
                fellTree(world, sp, pos);
            }
        });

        // Пассивные способности артефактов
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                String headId = CaserArtifacts.getArtifactId(player.getEquippedStack(EquipmentSlot.HEAD));
                String chestId = CaserArtifacts.getArtifactId(player.getEquippedStack(EquipmentSlot.CHEST));
                String feetId = CaserArtifacts.getArtifactId(player.getEquippedStack(EquipmentSlot.FEET));
                String handId = CaserArtifacts.getArtifactId(player.getMainHandStack());
                String offHandId = CaserArtifacts.getArtifactId(player.getOffHandStack());

                boolean wantsFlight = "flight_boots".equals(feetId) || "flying_toilet".equals(headId);

                // 1. Полёт (Ботинки Полёта или Реактивный Унитаз на голове)
                if (!player.isCreative() && !player.isSpectator()) {
                    if (wantsFlight) {
                        if (!player.getAbilities().allowFlying) {
                            player.getAbilities().allowFlying = true;
                            player.sendAbilitiesUpdate();
                        }
                        FLIGHT_GRANTED.add(player.getUuid());
                    } else if (FLIGHT_GRANTED.contains(player.getUuid())) {
                        player.getAbilities().allowFlying = false;
                        player.getAbilities().flying = false;
                        player.sendAbilitiesUpdate();
                        FLIGHT_GRANTED.remove(player.getUuid());
                    }
                }

                // Эффект дыма для Реактивного Унитаза при полёте
                if ("flying_toilet".equals(headId) && player.getAbilities().flying) {
                    ServerWorld sw = player.getServerWorld();
                    sw.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, player.getX(), player.getY() + 0.3, player.getZ(), 2, 0.2, 0.1, 0.2, 0.01);
                }

                // 2. Моноколесо в руке — дикая скорость по земле
                if ("monowheel".equals(handId) || "monowheel".equals(offHandId)) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 25, 4, true, false));
                    if (player.isSprinting()) {
                        ServerWorld sw = player.getServerWorld();
                        sw.spawnParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1, player.getZ(), 2, 0.15, 0.05, 0.15, 0.02);
                    }
                }

                // 3. Сапоги Гермеса
                if ("hermes_boots".equals(feetId)) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 40, 2, true, false));
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 40, 1, true, false));
                }

                // 4. Кираса Титана
                if ("titan_chestplate".equals(chestId)) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 60, 1, true, false));
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 40, 0, true, false));
                }

                // 5. Бур Шахтёра
                if ("miner_drill".equals(handId)) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 40, 2, true, false));
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 240, 0, true, false));
                }

                // 6. Талисман Регенерации
                if (hasArtifactInInventory(player, "regen_talisman")) {
                    if (!player.hasStatusEffect(StatusEffects.REGENERATION)) {
                        player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 60, 0, true, false));
                    }
                }
            }
        });

        // Активные способности по ПКМ
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getStackInHand(hand);
            String artId = CaserArtifacts.getArtifactId(stack);
            if (artId == null || world.isClient || !(player instanceof ServerPlayerEntity sp)) {
                return TypedActionResult.pass(stack);
            }

            // Реактивный Унитаз — надевается на голову по ПКМ!
            if ("flying_toilet".equals(artId)) {
                ItemStack currentHead = sp.getEquippedStack(EquipmentSlot.HEAD).copy();
                ItemStack toiletToEquip = stack.copy();
                sp.equipStack(EquipmentSlot.HEAD, toiletToEquip);
                sp.setStackInHand(hand, currentHead);
                world.playSound(null, sp.getBlockPos(), SoundEvents.ITEM_ARMOR_EQUIP_GENERIC.value(), SoundCategory.PLAYERS, 1.0f, 1.0f);
                sp.sendMessage(Text.literal("§b[CASER] §fРеактивный Унитаз надет на голову! Жми двойной пробел для полёта!"), true);
                return TypedActionResult.success(sp.getStackInHand(hand));
            }

            if (sp.getItemCooldownManager().isCoolingDown(stack.getItem())) {
                return TypedActionResult.pass(stack);
            }

            if ("monowheel".equals(artId)) {
                Vec3d look = sp.getRotationVector();
                sp.addVelocity(look.x * 1.6, 0.35, look.z * 1.6);
                sp.velocityModified = true;
                world.playSound(null, sp.getBlockPos(), SoundEvents.ENTITY_MINECART_RIDING, SoundCategory.PLAYERS, 1.0f, 1.5f);
                sp.getServerWorld().spawnParticles(ParticleTypes.FLAME, sp.getX(), sp.getY() + 0.2, sp.getZ(), 12, 0.2, 0.1, 0.2, 0.05);
                sp.getItemCooldownManager().set(stack.getItem(), 25);
                return TypedActionResult.success(stack);
            }

            if ("clown_horn".equals(artId)) {
                world.playSound(null, sp.getBlockPos(), SoundEvents.EVENT_RAID_HORN.value(), SoundCategory.PLAYERS, 1.0f, 1.8f);
                Box area = sp.getBoundingBox().expand(10.0);
                for (LivingEntity mob : world.getEntitiesByClass(LivingEntity.class, area, e -> e != sp)) {
                    mob.addVelocity(0, 0.9, 0);
                    mob.velocityModified = true;
                }
                sp.getServerWorld().spawnParticles(ParticleTypes.NOTE, sp.getX(), sp.getY() + 1.5, sp.getZ(), 20, 2.0, 1.0, 2.0, 0.5);
                sp.getItemCooldownManager().set(stack.getItem(), 40);
                return TypedActionResult.success(stack);
            }

            if ("shawarma".equals(artId)) {
                sp.getHungerManager().setFoodLevel(20);
                sp.getHungerManager().setSaturationLevel(20.0f);
                sp.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 600, 2));
                sp.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 1));
                world.playSound(null, sp.getBlockPos(), SoundEvents.ENTITY_PLAYER_BURP, SoundCategory.PLAYERS, 1.0f, 1.0f);
                sp.sendMessage(Text.literal("§6[CASER] §fШаурма была божественной! (+5 золотых сердец)"), true);
                sp.getItemCooldownManager().set(stack.getItem(), 80);
                return TypedActionResult.success(stack);
            }

            if ("teleport_wand".equals(artId)) {
                Vec3d look = sp.getRotationVector();
                Vec3d target = sp.getPos().add(look.multiply(18.0));
                sp.teleport(sp.getServerWorld(), target.x, target.y + 0.5, target.z, sp.getYaw(), sp.getPitch());
                sp.fallDistance = 0f;
                world.playSound(null, sp.getBlockPos(), SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0f, 1.2f);
                sp.getItemCooldownManager().set(stack.getItem(), 60);
                return TypedActionResult.success(stack);
            }

            if ("fireball_staff".equals(artId)) {
                Vec3d look = sp.getRotationVector();
                FireballEntity fireball = new FireballEntity(world, sp, look.multiply(1.6), 3);
                fireball.setPosition(sp.getX() + look.x * 1.5, sp.getEyeY() - 0.2, sp.getZ() + look.z * 1.5);
                world.spawnEntity(fireball);
                world.playSound(null, sp.getBlockPos(), SoundEvents.ENTITY_GHAST_SHOOT, SoundCategory.PLAYERS, 1.0f, 1.0f);
                sp.getItemCooldownManager().set(stack.getItem(), 40);
                return TypedActionResult.success(stack);
            }

            if ("lightning_staff".equals(artId)) {
                HitResult hit = sp.raycast(45.0, 0.0f, false);
                Vec3d pos = hit.getPos();
                LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(world);
                if (bolt != null) {
                    bolt.refreshPositionAfterTeleport(pos);
                    world.spawnEntity(bolt);
                }
                sp.getItemCooldownManager().set(stack.getItem(), 80);
                return TypedActionResult.success(stack);
            }

            return TypedActionResult.pass(stack);
        });

        // Боевые способности (Клинок Вампира и запуск в стратосферу от Банхаммера Админа)
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!world.isClient && player instanceof ServerPlayerEntity sp) {
                String artId = CaserArtifacts.getArtifactId(sp.getMainHandStack());
                if ("vampire_blade".equals(artId)) {
                    sp.heal(2.0f);
                } else if ("ban_hammer".equals(artId)) {
                    Vec3d dir = sp.getRotationVector();
                    Vec3d horiz = new Vec3d(dir.x, 0, dir.z);
                    if (horiz.lengthSquared() > 0.0001) {
                        horiz = horiz.normalize();
                    }
                    entity.setOnGround(false);
                    entity.setVelocity(horiz.x * 4.2, 6.5, horiz.z * 4.2);
                    entity.velocityModified = true;

                    sp.getServerWorld().spawnParticles(ParticleTypes.EXPLOSION_EMITTER, entity.getX(), entity.getY() + 1.0, entity.getZ(), 1, 0, 0, 0, 0);
                    world.playSound(null, entity.getBlockPos(), SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 1.2f, 0.8f);
                    world.playSound(null, entity.getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.PLAYERS, 0.8f, 1.2f);
                }
            }
            return ActionResult.PASS;
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(CommandManager.literal("caser")
                    .then(CommandManager.literal("give")
                            .executes(ctx -> {
                                ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                ItemStack item = new ItemStack(Items.NETHER_STAR);
                                item.set(DataComponentTypes.CUSTOM_NAME,
                                        Text.literal("CASER Терминал").formatted(Formatting.AQUA, Formatting.BOLD));
                                player.getInventory().offerOrDrop(item);
                                player.sendMessage(Text.literal("§b[CASER] §fВам выдан терминал! Нажмите ПКМ с ним в руке."), false);
                                return 1;
                            }))
                    .then(CommandManager.literal("artifact")
                            .then(CommandManager.argument("id", StringArgumentType.word())
                                    .executes(ctx -> {
                                        ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                        String id = StringArgumentType.getString(ctx, "id");
                                        ItemStack art = CaserArtifacts.createById(id);
                                        if (!art.isEmpty()) {
                                            player.getInventory().offerOrDrop(art);
                                            player.sendMessage(Text.literal("§b[CASER] §fВыдан артефакт: ").append(art.getName()), false);
                                        } else {
                                            player.sendMessage(Text.literal("§b[CASER] §cНеизвестный ID. Доступны: " + String.join(", ", CaserArtifacts.ARTIFACTS.keySet())), false);
                                        }
                                        return 1;
                                    })))
                    .then(CommandManager.literal("add")
                            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                                    .executes(ctx -> {
                                        ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                        int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                        PlayerData d = getData(player.getUuid());
                                        d.balance += amount;
                                        player.sendMessage(Text.literal("§b[CASER] §a+" + amount + " CAS§f. Баланс: §e" + d.balance + " CAS"), false);
                                        return 1;
                                    })))
                    .then(CommandManager.literal("sellall")
                            .executes(ctx -> {
                                ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                int earned = sellAllItems(player);
                                PlayerData d = getData(player.getUuid());
                                if (earned > 0) {
                                    d.balance += earned;
                                    player.sendMessage(Text.literal("§b[CASER] §fПроданы все предметы из инвентаря на сумму §a+" + earned + " CAS§f! Баланс: §e" + d.balance + " CAS"), false);
                                } else {
                                    player.sendMessage(Text.literal("§b[CASER] §cВ основном инвентаре нет предметов для продажи (терминал и броня не продаются)."), false);
                                }
                                return 1;
                            }))
                    .then(CommandManager.literal("sellhand")
                            .executes(ctx -> {
                                ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                ItemStack hand = player.getMainHandStack();
                                if (hand.isEmpty() || isTerminal(hand)) {
                                    player.sendMessage(Text.literal("§b[CASER] §cВозьмите в руку предмет для продажи (терминал продать нельзя)."), false);
                                    return 1;
                                }
                                int earned = getUnitPrice(hand) * hand.getCount();
                                player.getInventory().setStack(player.getInventory().selectedSlot, ItemStack.EMPTY);
                                PlayerData d = getData(player.getUuid());
                                d.balance += earned;
                                player.sendMessage(Text.literal("§b[CASER] §fПредмет в руке продан за §a+" + earned + " CAS§f! Баланс: §e" + d.balance + " CAS"), false);
                                return 1;
                            }))
                    .then(CommandManager.literal("store")
                            .then(CommandManager.argument("caseId", StringArgumentType.word())
                                    .then(CommandManager.argument("dropIndex", IntegerArgumentType.integer(0))
                                            .executes(ctx -> {
                                                ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                                String caseId = StringArgumentType.getString(ctx, "caseId");
                                                int dropIndex = IntegerArgumentType.getInteger(ctx, "dropIndex");
                                                PlayerData d = getData(player.getUuid());
                                                d.inventory.add(new StoredItem(caseId, dropIndex));
                                                return 1;
                                            }))))
                    .then(CommandManager.literal("withdraw")
                            .then(CommandManager.argument("invIndex", IntegerArgumentType.integer(0))
                                    .executes(ctx -> {
                                        ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                        int invIndex = IntegerArgumentType.getInteger(ctx, "invIndex");
                                        PlayerData d = getData(player.getUuid());
                                        if (invIndex >= 0 && invIndex < d.inventory.size()) {
                                            StoredItem item = d.inventory.remove(invIndex);
                                            CaserCases.DropEntry drop = item.getDrop();
                                            if (drop != null) {
                                                player.getInventory().offerOrDrop(drop.createStack(player.getRegistryManager()));
                                                player.sendMessage(Text.literal("§b[CASER] §fВы вывели в инвентарь: §e" + drop.name), false);
                                            }
                                        }
                                        return 1;
                                    })))
                    .then(CommandManager.literal("sellinv")
                            .then(CommandManager.argument("invIndex", IntegerArgumentType.integer(0))
                                    .executes(ctx -> {
                                        ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                        int invIndex = IntegerArgumentType.getInteger(ctx, "invIndex");
                                        PlayerData d = getData(player.getUuid());
                                        if (invIndex >= 0 && invIndex < d.inventory.size()) {
                                            StoredItem item = d.inventory.remove(invIndex);
                                            CaserCases.DropEntry drop = item.getDrop();
                                            if (drop != null) {
                                                d.balance += drop.sellPrice;
                                                player.sendMessage(Text.literal("§b[CASER] §fПродано: §e" + drop.name + " §fза §a+" + drop.sellPrice + " CAS"), false);
                                            }
                                        }
                                        return 1;
                                    })))
                    .then(CommandManager.literal("upgrade")
                            .then(CommandManager.argument("invIndex", IntegerArgumentType.integer(0))
                                    .then(CommandManager.argument("targetCaseId", StringArgumentType.word())
                                            .then(CommandManager.argument("targetDropIndex", IntegerArgumentType.integer(0))
                                                    .then(CommandManager.argument("win", IntegerArgumentType.integer(0, 1))
                                                            .executes(ctx -> {
                                                                ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                                                int invIndex = IntegerArgumentType.getInteger(ctx, "invIndex");
                                                                String targetCaseId = StringArgumentType.getString(ctx, "targetCaseId");
                                                                int targetDropIndex = IntegerArgumentType.getInteger(ctx, "targetDropIndex");
                                                                boolean win = IntegerArgumentType.getInteger(ctx, "win") == 1;

                                                                PlayerData d = getData(player.getUuid());
                                                                if (invIndex >= 0 && invIndex < d.inventory.size()) {
                                                                    d.inventory.remove(invIndex);
                                                                    d.upgradesDone++;
                                                                    if (win) {
                                                                        d.inventory.add(new StoredItem(targetCaseId, targetDropIndex));
                                                                        CaserCases.DropEntry won = new StoredItem(targetCaseId, targetDropIndex).getDrop();
                                                                        if (won != null) d.bestDrop = won.name;
                                                                    }
                                                                }
                                                                return 1;
                                                            }))))))
                    .then(CommandManager.literal("quicksell")
                            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1))
                                    .executes(ctx -> {
                                        ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                        int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                        PlayerData d = getData(player.getUuid());
                                        d.balance += amount;
                                        player.sendMessage(Text.literal("§b[CASER] §fДроп продан за §a+" + amount + " CAS§f! Баланс: §e" + d.balance + " CAS"), false);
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

    private static void fellTree(World world, ServerPlayerEntity player, BlockPos startPos) {
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(startPos);
        visited.add(startPos);

        MULTI_BREAKING.add(player.getUuid());
        try {
            int broken = 0;
            while (!queue.isEmpty() && broken < 180) {
                BlockPos current = queue.poll();
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = 0; dy <= 1; dy++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            if (dx == 0 && dy == 0 && dz == 0) continue;
                            BlockPos next = current.add(dx, dy, dz);
                            if (visited.add(next)) {
                                BlockState nextState = world.getBlockState(next);
                                if (nextState.isIn(BlockTags.LOGS)) {
                                    queue.add(next);
                                    player.interactionManager.tryBreakBlock(next);
                                    broken++;
                                } else if (nextState.isIn(BlockTags.LEAVES)) {
                                    player.interactionManager.tryBreakBlock(next);
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            MULTI_BREAKING.remove(player.getUuid());
        }
    }

    private static Direction.Axis getBreakAxis(ServerPlayerEntity player) {
        HitResult hit = player.raycast(6.0, 0.0f, false);
        if (hit instanceof BlockHitResult bhr) {
            return bhr.getSide().getAxis();
        }
        float pitch = player.getPitch();
        if (Math.abs(pitch) > 55.0f) {
            return Direction.Axis.Y;
        }
        return player.getHorizontalFacing().getAxis();
    }

    private static boolean hasArtifactInInventory(ServerPlayerEntity player, String id) {
        for (int i = 0; i < player.getInventory().size(); i++) {
            if (id.equals(CaserArtifacts.getArtifactId(player.getInventory().getStack(i)))) {
                return true;
            }
        }
        return false;
    }

    public static CaserCases.CaseDef findCase(String id) {
        for (CaserCases.CaseDef c : CaserCases.ALL_CASES) {
            if (c.id.equals(id)) return c;
        }
        return null;
    }

    private static boolean isTerminal(ItemStack stack) {
        if (stack.isOf(Items.NETHER_STAR)) {
            Text customName = stack.get(DataComponentTypes.CUSTOM_NAME);
            if (customName != null && customName.getString().contains("CASER")) {
                return true;
            }
        }
        return false;
    }

    private static int sellAllItems(ServerPlayerEntity player) {
        int total = 0;
        for (int i = 0; i < player.getInventory().main.size(); i++) {
            ItemStack stack = player.getInventory().main.get(i);
            if (!stack.isEmpty() && !isTerminal(stack)) {
                total += getUnitPrice(stack) * stack.getCount();
                player.getInventory().main.set(i, ItemStack.EMPTY);
            }
        }
        return total;
    }

    private static int getUnitPrice(ItemStack stack) {
        String artId = CaserArtifacts.getArtifactId(stack);
        if (artId != null) {
            return switch (artId) {
                case "clown_horn" -> 90;
                case "shawarma" -> 220;
                case "monowheel" -> 350;
                case "hermes_boots" -> 400;
                case "lumber_axe" -> 850;
                case "regen_talisman" -> 950;
                case "miner_drill" -> 1400;
                case "flying_toilet" -> 1800;
                case "ban_hammer" -> 2200;
                case "fireball_staff" -> 2500;
                case "teleport_wand" -> 2600;
                case "vampire_blade" -> 3200;
                case "flight_boots" -> 3500;
                case "titan_chestplate" -> 8500;
                case "lightning_staff" -> 14000;
                default -> 1000;
            };
        }

        Item item = stack.getItem();
        int base;
        if (item == Items.COAL || item == Items.CHARCOAL) base = 2;
        else if (item == Items.RAW_IRON) base = 5;
        else if (item == Items.IRON_INGOT) base = 7;
        else if (item == Items.IRON_BLOCK) base = 60;
        else if (item == Items.RAW_GOLD) base = 10;
        else if (item == Items.GOLD_INGOT) base = 15;
        else if (item == Items.GOLD_BLOCK) base = 135;
        else if (item == Items.EMERALD) base = 35;
        else if (item == Items.EMERALD_BLOCK) base = 315;
        else if (item == Items.DIAMOND) base = 100;
        else if (item == Items.DIAMOND_BLOCK) base = 900;
        else if (item == Items.ANCIENT_DEBRIS) base = 500;
        else if (item == Items.NETHERITE_INGOT) base = 2000;
        else if (item == Items.NETHERITE_BLOCK) base = 11000;
        else if (item == Items.GOLDEN_APPLE) base = 250;
        else if (item == Items.ENCHANTED_GOLDEN_APPLE) base = 3500;
        else if (item == Items.TOTEM_OF_UNDYING) base = 900;
        else if (item == Items.NETHER_STAR) base = 4000;
        else if (item == Items.BEACON) base = 5000;
        else if (item == Items.ELYTRA) base = 6500;
        else if (item == Items.DRAGON_EGG) base = 15000;
        else if (item == Items.HEAVY_CORE) base = 18000;
        else if (item == Items.MACE) base = 20000;
        else if (item == Items.SHULKER_BOX || item == Items.SHULKER_SHELL) base = 850;
        else if (stack.getMaxCount() == 1) base = 25;
        else if (stack.getMaxCount() == 16) base = 5;
        else base = 1;

        if (stack.hasEnchantments()) {
            base = (int) Math.round(base * 1.5);
        }
        return Math.max(1, base);
    }
}
