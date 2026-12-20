package ru.caser.minecraft;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class CaserCases {

    public enum Rarity {
        COMMON("Обычный", 0xFFB0C3D9, 45),
        RARE("Редкий", 0xFF4B69FF, 30),
        MYTHICAL("Мифический", 0xFF8847FF, 15),
        LEGENDARY("Легендарный", 0xFFD32CE6, 7),
        ANCIENT("Тайный", 0xFFEB4B4B, 2),
        EXCEEDINGLY_RARE("Артефакт", 0xFFFFD700, 1);

        public final String title;
        public final int color;
        public final int weight;

        Rarity(String title, int color, int weight) {
            this.title = title;
            this.color = color;
            this.weight = weight;
        }
    }

    public static class DropEntry {
        public final String name;
        public final Item item;
        public final int count;
        public final Rarity rarity;
        public final int sellPrice;
        public final Map<RegistryKey<Enchantment>, Integer> enchants;
        public final String artifactId;

        public DropEntry(String name, Item item, int count, Rarity rarity, int sellPrice) {
            this(name, item, count, rarity, sellPrice, Map.of(), null);
        }

        public DropEntry(String name, Item item, int count, Rarity rarity, int sellPrice,
                         Map<RegistryKey<Enchantment>, Integer> enchants) {
            this(name, item, count, rarity, sellPrice, enchants, null);
        }

        public DropEntry(String name, Item item, int count, Rarity rarity, int sellPrice,
                         Map<RegistryKey<Enchantment>, Integer> enchants, String artifactId) {
            this.name = name;
            this.item = item;
            this.count = count;
            this.rarity = rarity;
            this.sellPrice = sellPrice;
            this.enchants = enchants;
            this.artifactId = artifactId;
        }

        public ItemStack createStack(RegistryWrapper.WrapperLookup registries) {
            if (artifactId != null) {
                ItemStack art = CaserArtifacts.createById(artifactId);
                if (!art.isEmpty()) return art;
            }
            ItemStack stack = new ItemStack(item, count);
            if (registries != null && !enchants.isEmpty()) {
                var enchLookup = registries.getWrapperOrThrow(RegistryKeys.ENCHANTMENT);
                for (var entry : enchants.entrySet()) {
                    enchLookup.getOptional(entry.getKey()).ifPresent(ref -> stack.addEnchantment(ref, entry.getValue()));
                }
            }
            return stack;
        }
    }

    public static class CaseDef {
        public final String id;
        public final String name;
        public final int price;
        public final Item icon;
        public final List<DropEntry> drops;

        public CaseDef(String id, String name, int price, Item icon, List<DropEntry> drops) {
            this.id = id;
            this.name = name;
            this.price = price;
            this.icon = icon;
            this.drops = drops;
        }

        public DropEntry roll(Random random) {
            int totalWeight = 0;
            for (DropEntry d : drops) totalWeight += d.rarity.weight;
            int r = random.nextInt(totalWeight);
            int cur = 0;
            for (DropEntry d : drops) {
                cur += d.rarity.weight;
                if (r < cur) return d;
            }
            return drops.get(0);
        }
    }

    public static final List<CaseDef> ALL_CASES = new ArrayList<>();

    static {
        // 1. Новичок (50 CAS)
        ALL_CASES.add(new CaseDef("novice", "Кейс Новичка", 50, Items.WOODEN_SWORD, List.of(
                new DropEntry("Хлеб x16", Items.BREAD, 16, Rarity.COMMON, 25),
                new DropEntry("Уголь x32", Items.COAL, 32, Rarity.COMMON, 30),
                new DropEntry("Клоунский Гудок", Items.GOAT_HORN, 1, Rarity.RARE, 90, Map.of(), "clown_horn"),
                new DropEntry("Золотой слиток x4", Items.GOLD_INGOT, 4, Rarity.MYTHICAL, 80),
                new DropEntry("Моноколесо", Items.MINECART, 1, Rarity.LEGENDARY, 250, Map.of(), "monowheel"),
                new DropEntry("Сапоги Гермеса", Items.LEATHER_BOOTS, 1, Rarity.ANCIENT, 400, Map.of(), "hermes_boots")
        )));

        // 2. Фермерский (100 CAS)
        ALL_CASES.add(new CaseDef("farmer", "Фермерский кейс", 100, Items.GOLDEN_CARROT, List.of(
                new DropEntry("Стейк x16", Items.COOKED_BEEF, 16, Rarity.COMMON, 50),
                new DropEntry("Золотая морковь x16", Items.GOLDEN_CARROT, 16, Rarity.RARE, 110),
                new DropEntry("Божественная Шаурма", Items.COOKED_BEEF, 1, Rarity.RARE, 220, Map.of(), "shawarma"),
                new DropEntry("Бирка x2", Items.NAME_TAG, 2, Rarity.MYTHICAL, 180),
                new DropEntry("Седло", Items.SADDLE, 1, Rarity.LEGENDARY, 260),
                new DropEntry("Талисман Регенерации", Items.TOTEM_OF_UNDYING, 1, Rarity.EXCEEDINGLY_RARE, 950, Map.of(), "regen_talisman")
        )));

        // 3. Шахтёрский (200 CAS)
        ALL_CASES.add(new CaseDef("miner", "Шахтёрский кейс", 200, Items.IRON_PICKAXE, List.of(
                new DropEntry("Железный блок x4", Items.IRON_BLOCK, 4, Rarity.COMMON, 110),
                new DropEntry("Редстоун блок x8", Items.REDSTONE_BLOCK, 8, Rarity.COMMON, 120),
                new DropEntry("Золотой блок x3", Items.GOLD_BLOCK, 3, Rarity.RARE, 220),
                new DropEntry("Моноколесо", Items.MINECART, 1, Rarity.MYTHICAL, 350, Map.of(), "monowheel"),
                new DropEntry("Алмазная кирка", Items.DIAMOND_PICKAXE, 1, Rarity.LEGENDARY, 550,
                        Map.of(Enchantments.EFFICIENCY, 4, Enchantments.UNBREAKING, 3)),
                new DropEntry("Бур Шахтёра", Items.NETHERITE_PICKAXE, 1, Rarity.ANCIENT, 1400, Map.of(), "miner_drill")
        )));

        // 4. Строительный (300 CAS)
        ALL_CASES.add(new CaseDef("builder", "Строительный кейс", 300, Items.BRICKS, List.of(
                new DropEntry("Кварцевый блок x32", Items.QUARTZ_BLOCK, 32, Rarity.COMMON, 150),
                new DropEntry("Светокамень x32", Items.GLOWSTONE, 32, Rarity.RARE, 280),
                new DropEntry("Морской фонарь x16", Items.SEA_LANTERN, 16, Rarity.RARE, 320),
                new DropEntry("Обсидиан x32", Items.OBSIDIAN, 32, Rarity.MYTHICAL, 450),
                new DropEntry("Реактивный Унитаз", Items.QUARTZ_STAIRS, 1, Rarity.LEGENDARY, 1200, Map.of(), "flying_toilet"),
                new DropEntry("Жезл Телепортации", Items.END_ROD, 1, Rarity.EXCEEDINGLY_RARE, 2600, Map.of(), "teleport_wand")
        )));

        // 5. Алхимический (450 CAS)
        ALL_CASES.add(new CaseDef("alchemy", "Алхимический кейс", 450, Items.BREWING_STAND, List.of(
                new DropEntry("Светопыль x16", Items.GLOWSTONE_DUST, 16, Rarity.COMMON, 200),
                new DropEntry("Огненный стержень x8", Items.BLAZE_ROD, 8, Rarity.RARE, 420),
                new DropEntry("Божественная Шаурма", Items.COOKED_BEEF, 1, Rarity.MYTHICAL, 650, Map.of(), "shawarma"),
                new DropEntry("Пузырёк опыта x32", Items.EXPERIENCE_BOTTLE, 32, Rarity.MYTHICAL, 700),
                new DropEntry("Талисман Регенерации", Items.TOTEM_OF_UNDYING, 1, Rarity.LEGENDARY, 1200, Map.of(), "regen_talisman"),
                new DropEntry("Зачарованное золотое яблоко", Items.ENCHANTED_GOLDEN_APPLE, 1, Rarity.EXCEEDINGLY_RARE, 3500)
        )));

        // 6. Оружейный (600 CAS)
        ALL_CASES.add(new CaseDef("weapon", "Оружейный кейс", 600, Items.DIAMOND_SWORD, List.of(
                new DropEntry("Железный меч", Items.IRON_SWORD, 1, Rarity.COMMON, 250,
                        Map.of(Enchantments.SHARPNESS, 3)),
                new DropEntry("Лук Снайпера", Items.BOW, 1, Rarity.COMMON, 320,
                        Map.of(Enchantments.POWER, 4, Enchantments.INFINITY, 1)),
                new DropEntry("Арбалет", Items.CROSSBOW, 1, Rarity.RARE, 550,
                        Map.of(Enchantments.MULTISHOT, 1, Enchantments.QUICK_CHARGE, 3)),
                new DropEntry("Алмазный меч", Items.DIAMOND_SWORD, 1, Rarity.MYTHICAL, 900,
                        Map.of(Enchantments.SHARPNESS, 5, Enchantments.LOOTING, 3)),
                new DropEntry("Банхаммер Админа", Items.MACE, 1, Rarity.LEGENDARY, 2200, Map.of(), "ban_hammer"),
                new DropEntry("Клинок Вампира", Items.NETHERITE_SWORD, 1, Rarity.ANCIENT, 3200, Map.of(), "vampire_blade")
        )));

        // 7. Бронник (800 CAS)
        ALL_CASES.add(new CaseDef("armor", "Кейс Бронника", 800, Items.DIAMOND_CHESTPLATE, List.of(
                new DropEntry("Железный нагрудник", Items.IRON_CHESTPLATE, 1, Rarity.COMMON, 350,
                        Map.of(Enchantments.PROTECTION, 3)),
                new DropEntry("Черепаший панцирь", Items.TURTLE_HELMET, 1, Rarity.RARE, 750,
                        Map.of(Enchantments.RESPIRATION, 3, Enchantments.PROTECTION, 4)),
                new DropEntry("Сапоги Гермеса", Items.LEATHER_BOOTS, 1, Rarity.RARE, 900, Map.of(), "hermes_boots"),
                new DropEntry("Алмазный шлем", Items.DIAMOND_HELMET, 1, Rarity.MYTHICAL, 1050,
                        Map.of(Enchantments.PROTECTION, 4)),
                new DropEntry("Реактивный Унитаз", Items.QUARTZ_STAIRS, 1, Rarity.LEGENDARY, 1800, Map.of(), "flying_toilet"),
                new DropEntry("Ботинки Полёта", Items.GOLDEN_BOOTS, 1, Rarity.ANCIENT, 3500, Map.of(), "flight_boots")
        )));

        // 8. Незерский (1200 CAS)
        ALL_CASES.add(new CaseDef("nether", "Кейс Незера", 1200, Items.ANCIENT_DEBRIS, List.of(
                new DropEntry("Плачущий обсидиан x16", Items.CRYING_OBSIDIAN, 16, Rarity.COMMON, 550),
                new DropEntry("Золотой блок x8", Items.GOLD_BLOCK, 8, Rarity.RARE, 1100),
                new DropEntry("Древние обломки x2", Items.ANCIENT_DEBRIS, 2, Rarity.MYTHICAL, 1600),
                new DropEntry("Посох Огненного Шара", Items.BLAZE_ROD, 1, Rarity.LEGENDARY, 2500, Map.of(), "fireball_staff"),
                new DropEntry("Звезда Незера", Items.NETHER_STAR, 1, Rarity.ANCIENT, 4200),
                new DropEntry("Незеритовый блок", Items.NETHERITE_BLOCK, 1, Rarity.EXCEEDINGLY_RARE, 9500)
        )));

        // 9. Эндер-кейс (2000 CAS)
        ALL_CASES.add(new CaseDef("ender", "Эндер-кейс", 2000, Items.ENDER_EYE, List.of(
                new DropEntry("Жемчуг Края x16", Items.ENDER_PEARL, 16, Rarity.COMMON, 900),
                new DropEntry("Око Эндера x8", Items.ENDER_EYE, 8, Rarity.RARE, 1800),
                new DropEntry("Жезл Телепортации", Items.END_ROD, 1, Rarity.MYTHICAL, 2800, Map.of(), "teleport_wand"),
                new DropEntry("Драконье дыхание x8", Items.DRAGON_BREATH, 8, Rarity.LEGENDARY, 3400),
                new DropEntry("Ботинки Полёта", Items.GOLDEN_BOOTS, 1, Rarity.ANCIENT, 6500, Map.of(), "flight_boots"),
                new DropEntry("Яйцо дракона", Items.DRAGON_EGG, 1, Rarity.EXCEEDINGLY_RARE, 15000)
        )));

        // 10. Незеритовый (3500 CAS)
        ALL_CASES.add(new CaseDef("netherite", "Незеритовый кейс", 3500, Items.NETHERITE_INGOT, List.of(
                new DropEntry("Алмазный блок x4", Items.DIAMOND_BLOCK, 4, Rarity.COMMON, 1800),
                new DropEntry("Незеритовое улучшение", Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 1, Rarity.RARE, 3200),
                new DropEntry("Бур Шахтёра", Items.NETHERITE_PICKAXE, 1, Rarity.MYTHICAL, 4500, Map.of(), "miner_drill"),
                new DropEntry("Клинок Вампира", Items.NETHERITE_SWORD, 1, Rarity.LEGENDARY, 5500, Map.of(), "vampire_blade"),
                new DropEntry("Кираса Титана", Items.NETHERITE_CHESTPLATE, 1, Rarity.ANCIENT, 8500, Map.of(), "titan_chestplate"),
                new DropEntry("Незеритовый блок x2", Items.NETHERITE_BLOCK, 2, Rarity.EXCEEDINGLY_RARE, 16000)
        )));

        // 11. Босс-кейс (6000 CAS)
        ALL_CASES.add(new CaseDef("boss", "Кейс Боссов", 6000, Items.NETHER_STAR, List.of(
                new DropEntry("Золотое яблоко x8", Items.GOLDEN_APPLE, 8, Rarity.COMMON, 2800),
                new DropEntry("Тотем бессмертия x2", Items.TOTEM_OF_UNDYING, 2, Rarity.RARE, 5500),
                new DropEntry("Банхаммер Админа", Items.MACE, 1, Rarity.MYTHICAL, 7500, Map.of(), "ban_hammer"),
                new DropEntry("Ботинки Полёта", Items.GOLDEN_BOOTS, 1, Rarity.LEGENDARY, 9500, Map.of(), "flight_boots"),
                new DropEntry("Посох Молний Зевса", Items.TRIDENT, 1, Rarity.ANCIENT, 14000, Map.of(), "lightning_staff"),
                new DropEntry("Тяжёлое ядро", Items.HEAVY_CORE, 1, Rarity.EXCEEDINGLY_RARE, 22000)
        )));

        // 12. Тайный Артефакт (15000 CAS)
        ALL_CASES.add(new CaseDef("artifact", "Тайный Артефакт", 15000, Items.MACE, List.of(
                new DropEntry("Незеритовый блок", Items.NETHERITE_BLOCK, 1, Rarity.COMMON, 8000),
                new DropEntry("Ботинки Полёта", Items.GOLDEN_BOOTS, 1, Rarity.RARE, 13500, Map.of(), "flight_boots"),
                new DropEntry("Кираса Титана", Items.NETHERITE_CHESTPLATE, 1, Rarity.MYTHICAL, 18000, Map.of(), "titan_chestplate"),
                new DropEntry("Посох Молний Зевса", Items.TRIDENT, 1, Rarity.LEGENDARY, 26000, Map.of(), "lightning_staff"),
                new DropEntry("Яйцо дракона", Items.DRAGON_EGG, 1, Rarity.ANCIENT, 35000),
                new DropEntry("Незеритовый блок x5", Items.NETHERITE_BLOCK, 5, Rarity.EXCEEDINGLY_RARE, 55000)
        )));
    }
}
