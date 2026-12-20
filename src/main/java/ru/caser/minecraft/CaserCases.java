package ru.caser.minecraft;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.List;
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

        public DropEntry(String name, Item item, int count, Rarity rarity, int sellPrice) {
            this.name = name;
            this.item = item;
            this.count = count;
            this.rarity = rarity;
            this.sellPrice = sellPrice;
        }

        public ItemStack createStack() {
            return new ItemStack(item, count);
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
                new DropEntry("Золотой слиток x4", Items.GOLD_INGOT, 4, Rarity.MYTHICAL, 80),
                new DropEntry("Алмаз x1", Items.DIAMOND, 1, Rarity.LEGENDARY, 150),
                new DropEntry("Золотое яблоко", Items.GOLDEN_APPLE, 1, Rarity.ANCIENT, 300)
        )));

        // 2. Фермерский (100 CAS)
        ALL_CASES.add(new CaseDef("farmer", "Фермерский кейс", 100, Items.GOLDEN_CARROT, List.of(
                new DropEntry("Стейк x16", Items.COOKED_BEEF, 16, Rarity.COMMON, 50),
                new DropEntry("Золотая морковь x16", Items.GOLDEN_CARROT, 16, Rarity.RARE, 110),
                new DropEntry("Бутылочка мёда x8", Items.HONEY_BOTTLE, 8, Rarity.RARE, 120),
                new DropEntry("Бирка x2", Items.NAME_TAG, 2, Rarity.MYTHICAL, 180),
                new DropEntry("Седло", Items.SADDLE, 1, Rarity.LEGENDARY, 260),
                new DropEntry("Тотем бессмертия", Items.TOTEM_OF_UNDYING, 1, Rarity.EXCEEDINGLY_RARE, 900)
        )));

        // 3. Шахтёрский (200 CAS)
        ALL_CASES.add(new CaseDef("miner", "Шахтёрский кейс", 200, Items.IRON_PICKAXE, List.of(
                new DropEntry("Железный блок x4", Items.IRON_BLOCK, 4, Rarity.COMMON, 110),
                new DropEntry("Редстоун блок x8", Items.REDSTONE_BLOCK, 8, Rarity.COMMON, 120),
                new DropEntry("Золотой блок x3", Items.GOLD_BLOCK, 3, Rarity.RARE, 220),
                new DropEntry("Алмаз x4", Items.DIAMOND, 4, Rarity.MYTHICAL, 350),
                new DropEntry("Алмазная кирка", Items.DIAMOND_PICKAXE, 1, Rarity.LEGENDARY, 500),
                new DropEntry("Алмазный блок x2", Items.DIAMOND_BLOCK, 2, Rarity.ANCIENT, 1200)
        )));

        // 4. Строительный (300 CAS)
        ALL_CASES.add(new CaseDef("builder", "Строительный кейс", 300, Items.BRICKS, List.of(
                new DropEntry("Кварцевый блок x32", Items.QUARTZ_BLOCK, 32, Rarity.COMMON, 150),
                new DropEntry("Светокамень x32", Items.GLOWSTONE, 32, Rarity.RARE, 280),
                new DropEntry("Морской фонарь x16", Items.SEA_LANTERN, 16, Rarity.RARE, 320),
                new DropEntry("Обсидиан x32", Items.OBSIDIAN, 32, Rarity.MYTHICAL, 450),
                new DropEntry("Шалкеровый ящик", Items.SHULKER_BOX, 1, Rarity.LEGENDARY, 850),
                new DropEntry("Маяк", Items.BEACON, 1, Rarity.EXCEEDINGLY_RARE, 2500)
        )));

        // 5. Алхимический (450 CAS)
        ALL_CASES.add(new CaseDef("alchemy", "Алхимический кейс", 450, Items.BREWING_STAND, List.of(
                new DropEntry("Светопыль x16", Items.GLOWSTONE_DUST, 16, Rarity.COMMON, 200),
                new DropEntry("Огненный стержень x8", Items.BLAZE_ROD, 8, Rarity.RARE, 420),
                new DropEntry("Слеза гаста x4", Items.GHAST_TEAR, 4, Rarity.MYTHICAL, 650),
                new DropEntry("Пузырёк опыта x32", Items.EXPERIENCE_BOTTLE, 32, Rarity.MYTHICAL, 700),
                new DropEntry("Золотое яблоко x4", Items.GOLDEN_APPLE, 4, Rarity.LEGENDARY, 1100),
                new DropEntry("Зачарованное золотое яблоко", Items.ENCHANTED_GOLDEN_APPLE, 1, Rarity.EXCEEDINGLY_RARE, 3500)
        )));

        // 6. Оружейный (600 CAS)
        ALL_CASES.add(new CaseDef("weapon", "Оружейный кейс", 600, Items.DIAMOND_SWORD, List.of(
                new DropEntry("Железный меч", Items.IRON_SWORD, 1, Rarity.COMMON, 250),
                new DropEntry("Лук", Items.BOW, 1, Rarity.COMMON, 300),
                new DropEntry("Арбалет", Items.CROSSBOW, 1, Rarity.RARE, 550),
                new DropEntry("Алмазный меч", Items.DIAMOND_SWORD, 1, Rarity.MYTHICAL, 850),
                new DropEntry("Трезубец", Items.TRIDENT, 1, Rarity.LEGENDARY, 1600),
                new DropEntry("Незеритовый меч", Items.NETHERITE_SWORD, 1, Rarity.ANCIENT, 2800)
        )));

        // 7. Бронник (800 CAS)
        ALL_CASES.add(new CaseDef("armor", "Кейс Бронника", 800, Items.DIAMOND_CHESTPLATE, List.of(
                new DropEntry("Железный нагрудник", Items.IRON_CHESTPLATE, 1, Rarity.COMMON, 350),
                new DropEntry("Черепаший панцирь", Items.TURTLE_HELMET, 1, Rarity.RARE, 750),
                new DropEntry("Алмазные ботинки", Items.DIAMOND_BOOTS, 1, Rarity.RARE, 820),
                new DropEntry("Алмазный шлем", Items.DIAMOND_HELMET, 1, Rarity.MYTHICAL, 1050),
                new DropEntry("Алмазные поножи", Items.DIAMOND_LEGGINGS, 1, Rarity.LEGENDARY, 1400),
                new DropEntry("Алмазный нагрудник", Items.DIAMOND_CHESTPLATE, 1, Rarity.ANCIENT, 1900)
        )));

        // 8. Незерский (1200 CAS)
        ALL_CASES.add(new CaseDef("nether", "Кейс Незера", 1200, Items.ANCIENT_DEBRIS, List.of(
                new DropEntry("Плачущий обсидиан x16", Items.CRYING_OBSIDIAN, 16, Rarity.COMMON, 550),
                new DropEntry("Золотой блок x8", Items.GOLD_BLOCK, 8, Rarity.RARE, 1100),
                new DropEntry("Древние обломки x2", Items.ANCIENT_DEBRIS, 2, Rarity.MYTHICAL, 1600),
                new DropEntry("Незеритовый слиток", Items.NETHERITE_INGOT, 1, Rarity.LEGENDARY, 2400),
                new DropEntry("Звезда Незера", Items.NETHER_STAR, 1, Rarity.ANCIENT, 4200),
                new DropEntry("Незеритовый блок", Items.NETHERITE_BLOCK, 1, Rarity.EXCEEDINGLY_RARE, 9500)
        )));

        // 9. Эндер-кейс (2000 CAS)
        ALL_CASES.add(new CaseDef("ender", "Эндер-кейс", 2000, Items.ENDER_EYE, List.of(
                new DropEntry("Жемчуг Края x16", Items.ENDER_PEARL, 16, Rarity.COMMON, 900),
                new DropEntry("Око Эндера x8", Items.ENDER_EYE, 8, Rarity.RARE, 1800),
                new DropEntry("Панцирь шалкера x2", Items.SHULKER_SHELL, 2, Rarity.MYTHICAL, 2600),
                new DropEntry("Драконье дыхание x8", Items.DRAGON_BREATH, 8, Rarity.LEGENDARY, 3400),
                new DropEntry("Элитры", Items.ELYTRA, 1, Rarity.ANCIENT, 6500),
                new DropEntry("Яйцо дракона", Items.DRAGON_EGG, 1, Rarity.EXCEEDINGLY_RARE, 15000)
        )));

        // 10. Незеритовый (3500 CAS)
        ALL_CASES.add(new CaseDef("netherite", "Незеритовый кейс", 3500, Items.NETHERITE_INGOT, List.of(
                new DropEntry("Алмазный блок x4", Items.DIAMOND_BLOCK, 4, Rarity.COMMON, 1800),
                new DropEntry("Незеритовое улучшение", Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 1, Rarity.RARE, 3200),
                new DropEntry("Незеритовая кирка", Items.NETHERITE_PICKAXE, 1, Rarity.MYTHICAL, 4500),
                new DropEntry("Незеритовый меч", Items.NETHERITE_SWORD, 1, Rarity.LEGENDARY, 5200),
                new DropEntry("Незеритовый нагрудник", Items.NETHERITE_CHESTPLATE, 1, Rarity.ANCIENT, 7800),
                new DropEntry("Незеритовый блок x2", Items.NETHERITE_BLOCK, 2, Rarity.EXCEEDINGLY_RARE, 16000)
        )));

        // 11. Босс-кейс (6000 CAS)
        ALL_CASES.add(new CaseDef("boss", "Кейс Боссов", 6000, Items.NETHER_STAR, List.of(
                new DropEntry("Золотое яблоко x8", Items.GOLDEN_APPLE, 8, Rarity.COMMON, 2800),
                new DropEntry("Тотем бессмертия x2", Items.TOTEM_OF_UNDYING, 2, Rarity.RARE, 5500),
                new DropEntry("Звезда Незера x2", Items.NETHER_STAR, 2, Rarity.MYTHICAL, 7800),
                new DropEntry("Маяк", Items.BEACON, 1, Rarity.LEGENDARY, 9500),
                new DropEntry("Зачарованное золотое яблоко x2", Items.ENCHANTED_GOLDEN_APPLE, 2, Rarity.ANCIENT, 13000),
                new DropEntry("Тяжёлое ядро", Items.HEAVY_CORE, 1, Rarity.EXCEEDINGLY_RARE, 22000)
        )));

        // 12. Тайный Артефакт (15000 CAS)
        ALL_CASES.add(new CaseDef("artifact", "Тайный Артефакт", 15000, Items.MACE, List.of(
                new DropEntry("Незеритовый блок", Items.NETHERITE_BLOCK, 1, Rarity.COMMON, 8000),
                new DropEntry("Элитры", Items.ELYTRA, 1, Rarity.RARE, 13500),
                new DropEntry("Маяк x2", Items.BEACON, 2, Rarity.MYTHICAL, 18000),
                new DropEntry("Булава (Mace)", Items.MACE, 1, Rarity.LEGENDARY, 25000),
                new DropEntry("Яйцо дракона", Items.DRAGON_EGG, 1, Rarity.ANCIENT, 35000),
                new DropEntry("Незеритовый блок x5", Items.NETHERITE_BLOCK, 5, Rarity.EXCEEDINGLY_RARE, 55000)
        )));
    }
}
