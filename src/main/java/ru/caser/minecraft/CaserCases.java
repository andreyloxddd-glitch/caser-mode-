package ru.caser.minecraft;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.text.Text;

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

        public DropEntry(String name, String artifactId, Rarity rarity, int sellPrice) {
            this(name, CaserArtifacts.ARTIFACTS.get(artifactId).baseItem, 1, rarity, sellPrice, Map.of(), artifactId);
        }

        private DropEntry(String name, Item item, int count, Rarity rarity, int sellPrice,
                          Map<RegistryKey<Enchantment>, Integer> enchants, String artifactId) {
            this.name = name;
            this.item = item;
            this.count = count;
            this.rarity = rarity;
            this.sellPrice = sellPrice;
            this.enchants = enchants;
            this.artifactId = artifactId;
        }

        public ItemStack createStack() {
            return createStack(null);
        }

        public ItemStack createStack(RegistryWrapper.WrapperLookup registries) {
            if (artifactId != null) {
                ItemStack art = CaserArtifacts.createById(artifactId);
                if (!art.isEmpty()) return art;
            }
            ItemStack stack = new ItemStack(item, count);
            if (!enchants.isEmpty()) {
                stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("§b" + name));
                if (registries != null) {
                    var reg = registries.getWrapperOrThrow(RegistryKeys.ENCHANTMENT);
                    for (var entry : enchants.entrySet()) {
                        reg.getOptional(entry.getKey()).ifPresent(ref -> stack.addEnchantment(ref, entry.getValue()));
                    }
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
            for (DropEntry d : drops) {
                totalWeight += d.rarity.weight;
            }
            int r = random.nextInt(totalWeight);
            int current = 0;
            for (DropEntry d : drops) {
                current += d.rarity.weight;
                if (r < current) {
                    return d;
                }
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
                new DropEntry("Железный слиток x8", Items.IRON_INGOT, 8, Rarity.RARE, 55),
                new DropEntry("Клоунский Гудок", "clown_horn", Rarity.MYTHICAL, 90),
                new DropEntry("Алмаз x1", Items.DIAMOND, 1, Rarity.LEGENDARY, 150),
                new DropEntry("Моноколесо", "monowheel", Rarity.ANCIENT, 350)
        )));

        // 2. Фермерский (100 CAS)
        ALL_CASES.add(new CaseDef("farmer", "Фермерский кейс", 100, Items.GOLDEN_CARROT, List.of(
                new DropEntry("Стейк x16", Items.COOKED_BEEF, 16, Rarity.COMMON, 50),
                new DropEntry("Золотая морковь x16", Items.GOLDEN_CARROT, 16, Rarity.RARE, 110),
                new DropEntry("Бутылочка мёда x8", Items.HONEY_BOTTLE, 8, Rarity.RARE, 120),
                new DropEntry("Божественная Шаурма", "shawarma", Rarity.MYTHICAL, 220),
                new DropEntry("Топор Лесоруба", "lumber_axe", Rarity.LEGENDARY, 850),
                new DropEntry("Талисман Регенерации", "regen_talisman", Rarity.EXCEEDINGLY_RARE, 950)
        )));

        // 3. Шахтёрский (200 CAS)
        ALL_CASES.add(new CaseDef("miner", "Шахтёрский кейс", 200, Items.IRON_PICKAXE, List.of(
                new DropEntry("Железный блок x4", Items.IRON_BLOCK, 4, Rarity.COMMON, 110),
                new DropEntry("Редстоун блок x8", Items.REDSTONE_BLOCK, 8, Rarity.COMMON, 120),
                new DropEntry("Золотой блок x3", Items.GOLD_BLOCK, 3, Rarity.RARE, 220),
                new DropEntry("Моноколесо", "monowheel", Rarity.MYTHICAL, 350),
                new DropEntry("Кирка Удачи III", Items.DIAMOND_PICKAXE, 1, Rarity.LEGENDARY, 550,
                        Map.of(Enchantments.EFFICIENCY, 4, Enchantments.FORTUNE, 3)),
                new DropEntry("Бур Шахтёра", "miner_drill", Rarity.ANCIENT, 1400)
        )));

        // 4. Строительный (300 CAS)
        ALL_CASES.add(new CaseDef("builder", "Строительный кейс", 300, Items.BRICKS, List.of(
                new DropEntry("Кварцевый блок x32", Items.QUARTZ_BLOCK, 32, Rarity.COMMON, 150),
                new DropEntry("Светокамень x32", Items.GLOWSTONE, 32, Rarity.RARE, 280),
                new DropEntry("Морской фонарь x16", Items.SEA_LANTERN, 16, Rarity.RARE, 320),
                new DropEntry("Топор Лесоруба", "lumber_axe", Rarity.MYTHICAL, 850),
                new DropEntry("Шалкеровый ящик", Items.SHULKER_BOX, 1, Rarity.LEGENDARY, 950),
                new DropEntry("Реактивный Унитаз", "flying_toilet", Rarity.EXCEEDINGLY_RARE, 1800)
        )));

        // 5. Алхимический (450 CAS)
        ALL_CASES.add(new CaseDef("alchemy", "Алхимический кейс", 450, Items.BREWING_STAND, List.of(
                new DropEntry("Светопыль x16", Items.GLOWSTONE_DUST, 16, Rarity.COMMON, 200),
                new DropEntry("Огненный стержень x8", Items.BLAZE_ROD, 8, Rarity.RARE, 420),
                new DropEntry("Божественная Шаурма", "shawarma", Rarity.MYTHICAL, 550),
                new DropEntry("Талисман Регенерации", "regen_talisman", Rarity.MYTHICAL, 950),
                new DropEntry("Золотое яблоко x4", Items.GOLDEN_APPLE, 4, Rarity.LEGENDARY, 1100),
                new DropEntry("Зачарованное яблоко", Items.ENCHANTED_GOLDEN_APPLE, 1, Rarity.EXCEEDINGLY_RARE, 3500)
        )));

        // 6. Оружейный (600 CAS)
        ALL_CASES.add(new CaseDef("weapon", "Оружейный кейс", 600, Items.DIAMOND_SWORD, List.of(
                new DropEntry("Железный меч", Items.IRON_SWORD, 1, Rarity.COMMON, 250),
                new DropEntry("Лук Сила V", Items.BOW, 1, Rarity.COMMON, 450,
                        Map.of(Enchantments.POWER, 5, Enchantments.INFINITY, 1)),
                new DropEntry("Арбалет Залп", Items.CROSSBOW, 1, Rarity.RARE, 650,
                        Map.of(Enchantments.MULTISHOT, 1, Enchantments.QUICK_CHARGE, 3)),
                new DropEntry("Меч Острота V", Items.DIAMOND_SWORD, 1, Rarity.MYTHICAL, 1100,
                        Map.of(Enchantments.SHARPNESS, 5, Enchantments.FIRE_ASPECT, 2)),
                new DropEntry("Банхаммер Админа", "ban_hammer", Rarity.LEGENDARY, 2200),
                new DropEntry("Клинок Вампира", "vampire_blade", Rarity.ANCIENT, 3200)
        )));

        // 7. Бронник (800 CAS)
        ALL_CASES.add(new CaseDef("armor", "Кейс Бронника", 800, Items.DIAMOND_CHESTPLATE, List.of(
                new DropEntry("Железный нагрудник", Items.IRON_CHESTPLATE, 1, Rarity.COMMON, 350),
                new DropEntry("Сапоги Гермеса", "hermes_boots", Rarity.RARE, 750),
                new DropEntry("Ботинки Защита IV", Items.DIAMOND_BOOTS, 1, Rarity.RARE, 950,
                        Map.of(Enchantments.PROTECTION, 4, Enchantments.FEATHER_FALLING, 4)),
                new DropEntry("Шлем Защита IV", Items.DIAMOND_HELMET, 1, Rarity.MYTHICAL, 1200,
                        Map.of(Enchantments.PROTECTION, 4, Enchantments.RESPIRATION, 3)),
                new DropEntry("Реактивный Унитаз", "flying_toilet", Rarity.LEGENDARY, 1800),
                new DropEntry("Ботинки Полёта", "flight_boots", Rarity.ANCIENT, 3500)
        )));

        // 8. Незерский (1200 CAS)
        ALL_CASES.add(new CaseDef("nether", "Кейс Незера", 1200, Items.ANCIENT_DEBRIS, List.of(
                new DropEntry("Плачущий обсидиан x16", Items.CRYING_OBSIDIAN, 16, Rarity.COMMON, 550),
                new DropEntry("Золотой блок x8", Items.GOLD_BLOCK, 8, Rarity.RARE, 1100),
                new DropEntry("Древние обломки x2", Items.ANCIENT_DEBRIS, 2, Rarity.MYTHICAL, 1600),
                new DropEntry("Посох Огненного Шара", "fireball_staff", Rarity.LEGENDARY, 2500),
                new DropEntry("Звезда Незера", Items.NETHER_STAR, 1, Rarity.ANCIENT, 4200),
                new DropEntry("Незеритовый блок", Items.NETHERITE_BLOCK, 1, Rarity.EXCEEDINGLY_RARE, 9500)
        )));

        // 9. Эндер-кейс (2000 CAS)
        ALL_CASES.add(new CaseDef("ender", "Эндер-кейс", 2000, Items.ENDER_EYE, List.of(
                new DropEntry("Жемчуг Края x16", Items.ENDER_PEARL, 16, Rarity.COMMON, 900),
                new DropEntry("Око Эндера x8", Items.ENDER_EYE, 8, Rarity.RARE, 1800),
                new DropEntry("Жезл Телепортации", "teleport_wand", Rarity.MYTHICAL, 2600),
                new DropEntry("Ботинки Полёта", "flight_boots", Rarity.LEGENDARY, 3800),
                new DropEntry("Элитры Починка", Items.ELYTRA, 1, Rarity.ANCIENT, 6500,
                        Map.of(Enchantments.MENDING, 1, Enchantments.UNBREAKING, 3)),
                new DropEntry("Яйцо дракона", Items.DRAGON_EGG, 1, Rarity.EXCEEDINGLY_RARE, 15000)
        )));

        // 10. Незеритовый (3500 CAS)
        ALL_CASES.add(new CaseDef("netherite", "Незеритовый кейс", 3500, Items.NETHERITE_INGOT, List.of(
                new DropEntry("Алмазный блок x4", Items.DIAMOND_BLOCK, 4, Rarity.COMMON, 1800),
                new DropEntry("Незеритовое улучшение", Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 1, Rarity.RARE, 3200),
                new DropEntry("Незер. кирка Эфф. V", Items.NETHERITE_PICKAXE, 1, Rarity.MYTHICAL, 4800,
                        Map.of(Enchantments.EFFICIENCY, 5, Enchantments.FORTUNE, 3, Enchantments.MENDING, 1)),
                new DropEntry("Клинок Вампира", "vampire_blade", Rarity.LEGENDARY, 5500),
                new DropEntry("Кираса Титана", "titan_chestplate", Rarity.ANCIENT, 8500),
                new DropEntry("Незеритовый блок x2", Items.NETHERITE_BLOCK, 2, Rarity.EXCEEDINGLY_RARE, 16000)
        )));

        // 11. Босс-кейс (6000 CAS)
        ALL_CASES.add(new CaseDef("boss", "Кейс Боссов", 6000, Items.NETHER_STAR, List.of(
                new DropEntry("Золотое яблоко x8", Items.GOLDEN_APPLE, 8, Rarity.COMMON, 2800),
                new DropEntry("Банхаммер Админа", "ban_hammer", Rarity.RARE, 5500),
                new DropEntry("Звезда Незера x2", Items.NETHER_STAR, 2, Rarity.MYTHICAL, 7800),
                new DropEntry("Ботинки Полёта", "flight_boots", Rarity.LEGENDARY, 9500),
                new DropEntry("Посох Молний Зевса", "lightning_staff", Rarity.ANCIENT, 14000),
                new DropEntry("Тяжёлое ядро", Items.HEAVY_CORE, 1, Rarity.EXCEEDINGLY_RARE, 22000)
        )));

        // 12. Тайный Артефакт (15000 CAS)
        ALL_CASES.add(new CaseDef("artifact", "Тайный Артефакт", 15000, Items.MACE, List.of(
                new DropEntry("Незеритовый блок", Items.NETHERITE_BLOCK, 1, Rarity.COMMON, 8000),
                new DropEntry("Ботинки Полёта", "flight_boots", Rarity.RARE, 13500),
                new DropEntry("Посох Молний Зевса", "lightning_staff", Rarity.MYTHICAL, 18000),
                new DropEntry("Булава Плотность V", Items.MACE, 1, Rarity.LEGENDARY, 25000,
                        Map.of(Enchantments.DENSITY, 5, Enchantments.WIND_BURST, 3, Enchantments.MENDING, 1)),
                new DropEntry("Яйцо дракона", Items.DRAGON_EGG, 1, Rarity.ANCIENT, 35000),
                new DropEntry("Незеритовый блок x5", Items.NETHERITE_BLOCK, 5, Rarity.EXCEEDINGLY_RARE, 55000)
        )));
    }
}
