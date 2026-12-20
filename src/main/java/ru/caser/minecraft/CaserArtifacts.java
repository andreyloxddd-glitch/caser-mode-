package ru.caser.minecraft;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.UnbreakableComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CaserArtifacts {

    public static class ArtifactDef {
        public final String id;
        public final String name;
        public final Item baseItem;
        public final Formatting color;
        public final String abilityTitle;
        public final String description;

        public ArtifactDef(String id, String name, Item baseItem, Formatting color, String abilityTitle, String description) {
            this.id = id;
            this.name = name;
            this.baseItem = baseItem;
            this.color = color;
            this.abilityTitle = abilityTitle;
            this.description = description;
        }

        public ItemStack createStack() {
            ItemStack stack = new ItemStack(baseItem);
            stack.set(DataComponentTypes.CUSTOM_NAME,
                    Text.literal(name).formatted(color, Formatting.BOLD));
            List<Text> lore = new ArrayList<>();
            lore.add(Text.literal("§8[Артефакт CASER]"));
            lore.add(Text.literal("§eСпособность: §f" + abilityTitle));
            lore.add(Text.literal("§7" + description));
            lore.add(Text.literal("§0caser_id:" + id));
            stack.set(DataComponentTypes.LORE, new LoreComponent(lore));
            stack.set(DataComponentTypes.UNBREAKABLE, new UnbreakableComponent(true));
            stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
            return stack;
        }
    }

    public static final Map<String, ArtifactDef> ARTIFACTS = new LinkedHashMap<>();

    static {
        register(new ArtifactDef(
                "flight_boots",
                "Ботинки Полёта",
                Items.GOLDEN_BOOTS,
                Formatting.GOLD,
                "Крылья Икара",
                "Позволяют летать в режиме выживания, пока надеты"
        ));
        register(new ArtifactDef(
                "hermes_boots",
                "Сапоги Гермеса",
                Items.LEATHER_BOOTS,
                Formatting.AQUA,
                "Ветер Олимпа",
                "Дают Скорость III и Прыгучесть II при ношении"
        ));
        register(new ArtifactDef(
                "titan_chestplate",
                "Кираса Титана",
                Items.NETHERITE_CHESTPLATE,
                Formatting.RED,
                "Несокрушимость",
                "Даёт +4 золотых сердца и Сопротивление урону I"
        ));
        register(new ArtifactDef(
                "vampire_blade",
                "Клинок Вампира",
                Items.NETHERITE_SWORD,
                Formatting.DARK_RED,
                "Жажда крови",
                "Восстанавливает 1 сердце при каждом ударе по врагу"
        ));
        register(new ArtifactDef(
                "teleport_wand",
                "Жезл Телепортации",
                Items.END_ROD,
                Formatting.LIGHT_PURPLE,
                "Скачок в пространстве",
                "ПКМ: телепортирует на 18 блоков вперёд (перезарядка 3 сек)"
        ));
        register(new ArtifactDef(
                "fireball_staff",
                "Посох Огненного Шара",
                Items.BLAZE_ROD,
                Formatting.GOLD,
                "Гнев Ифрита",
                "ПКМ: выпускает взрывной огненный шар (перезарядка 2 сек)"
        ));
        register(new ArtifactDef(
                "lightning_staff",
                "Посох Молний Зевса",
                Items.TRIDENT,
                Formatting.YELLOW,
                "Удар с небес",
                "ПКМ: бьёт молнией туда, куда вы смотрите (перезарядка 4 сек)"
        ));
        register(new ArtifactDef(
                "miner_drill",
                "Бур Шахтёра",
                Items.NETHERITE_PICKAXE,
                Formatting.GREEN,
                "Туннель 3x3",
                "Копает область 3x3 блока! Даёт Спешку III и Ночное зрение (Shift — 1x1)"
        ));
        register(new ArtifactDef(
                "lumber_axe",
                "Топор Лесоруба",
                Items.NETHERITE_AXE,
                Formatting.GREEN,
                "Лесоповал",
                "Срубает всё дерево целиком с одного бревна! (Shift — 1 блок)"
        ));
        register(new ArtifactDef(
                "regen_talisman",
                "Талисман Регенерации",
                Items.TOTEM_OF_UNDYING,
                Formatting.LIGHT_PURPLE,
                "Дыхание жизни",
                "Постоянная Регенерация I, пока лежит в инвентаре"
        ));
        register(new ArtifactDef(
                "monowheel",
                "Моноколесо",
                Items.MINECART,
                Formatting.AQUA,
                "Курьерский дрифт",
                "Держи в руке для дикого разгона по земле, ПКМ — турбо-рывок с дымом!"
        ));
        register(new ArtifactDef(
                "clown_horn",
                "Клоунский Гудок",
                Items.GOAT_HORN,
                Formatting.LIGHT_PURPLE,
                "Цирк уехал",
                "ПКМ: гудит и заставляет всех мобов вокруг смешно подпрыгивать"
        ));
        register(new ArtifactDef(
                "ban_hammer",
                "Банхаммер Админа",
                Items.MACE,
                Formatting.RED,
                "Улетай на спавн",
                "Мега-удар запускает врага в космос и на 60 блоков назад!"
        ));
        register(new ArtifactDef(
                "shawarma",
                "Божественная Шаурма",
                Items.COOKED_BEEF,
                Formatting.GOLD,
                "Сытость на максимум",
                "ПКМ: полностью утоляет голод и даёт 5 золотых сердец (не тратится!)"
        ));
        register(new ArtifactDef(
                "flying_toilet",
                "Реактивный Унитаз",
                Items.QUARTZ_STAIRS,
                Formatting.WHITE,
                "Коричневая тяга",
                "ПКМ с унитазом в руке: надевает на голову! Даёт полёт и дым!"
        ));
    }

    private static void register(ArtifactDef def) {
        ARTIFACTS.put(def.id, def);
    }

    public static String getArtifactId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        LoreComponent lore = stack.get(DataComponentTypes.LORE);
        if (lore != null) {
            for (Text line : lore.lines()) {
                String str = line.getString();
                if (str.contains("caser_id:")) {
                    return str.substring(str.indexOf("caser_id:") + 9).trim();
                }
            }
        }
        return null;
    }

    public static ItemStack createById(String id) {
        ArtifactDef def = ARTIFACTS.get(id);
        return def != null ? def.createStack() : ItemStack.EMPTY;
    }
}
