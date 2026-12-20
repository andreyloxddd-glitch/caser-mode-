package ru.caser.minecraft;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class CaserScreen extends Screen {
    // 0 = 12 кейсов, 1 = просмотр кейса, 2 = рулетка, 3 = апгрейд со списками, 4 = инв CASER, 5 = профиль
    private int page = 0;
    private CaserCases.CaseDef selectedCase = CaserCases.ALL_CASES.get(0);

    // Переменные рулетки
    private final List<CaserCases.DropEntry> rouletteStrip = new ArrayList<>();
    private CaserCases.DropEntry wonDrop = null;
    private int wonDropIndex = 0;
    private float scrollOffset = 0f;
    private float targetOffset = 0f;
    private boolean spinning = false;
    private boolean spinFinished = false;
    private int lastTickSlot = -1;

    // Переменные режима Апгрейда со списками
    public static class TargetOption {
        public final String caseId;
        public final int dropIndex;
        public final CaserCases.DropEntry drop;

        public TargetOption(String caseId, int dropIndex, CaserCases.DropEntry drop) {
            this.caseId = caseId;
            this.dropIndex = dropIndex;
            this.drop = drop;
        }
    }

    private final List<TargetOption> allTargetOptions = new ArrayList<>();
    private int selectedInvIndex = -1;
    private int selectedTargetOptionIdx = 0;
    private int leftListOffset = 0;
    private int rightListOffset = 0;

    private boolean upgradeSpinning = false;
    private boolean upgradeFinished = false;
    private boolean upgradeWon = false;
    private float upgradeProgress = 0f;
    private float upgradeTarget = 0f;

    private final Random random = new Random();

    private static final int BG_MAIN = 0xEA182238;
    private static final int BG_HEADER = 0xFF212F4D;
    private static final int BG_CARD = 0xEE263556;
    private static final int BG_ROW = 0xDD1C2742;
    private static final int BG_ROW_SEL = 0xFF2B3E6B;
    private static final int ACCENT_CYAN = 0xFF38BDF8;
    private static final int ACCENT_BLUE = 0xFF60A5FA;
    private static final int ACCENT_GREEN = 0xFF22C55E;

    public CaserScreen() {
        super(Text.literal("CASER Minecraft"));
        buildTargetOptionsList();
    }

    private void buildTargetOptionsList() {
        allTargetOptions.clear();
        for (CaserCases.CaseDef c : CaserCases.ALL_CASES) {
            for (int i = 0; i < c.drops.size(); i++) {
                allTargetOptions.add(new TargetOption(c.id, i, c.drops.get(i)));
            }
        }
        allTargetOptions.sort(Comparator.comparingInt(o -> o.drop.sellPrice));
        if (allTargetOptions.size() > 15) {
            selectedTargetOptionIdx = 15;
        }
    }

    @Override
    protected void init() {
        super.init();
        rebuildWidgets();
    }

    private void rebuildWidgets() {
        clearChildren();
        int cx = this.width / 2;
        int top = Math.max(10, (this.height - 266) / 2);

        // Верхняя панель навигации
        addDrawableChild(ButtonWidget.builder(Text.literal(page <= 2 ? "§b§lКЕЙСЫ" : "Кейсы"), b -> {
            if (!spinning && !upgradeSpinning) { page = 0; rebuildWidgets(); }
        }).dimensions(cx - 118, top + 4, 54, 18).build());

        addDrawableChild(ButtonWidget.builder(Text.literal(page == 3 ? "§b§lАПГРЕЙД" : "Апгрейд"), b -> {
            if (!spinning && !upgradeSpinning) {
                page = 3;
                upgradeFinished = false;
                List<CaserMod.StoredItem> inv = getLocalData().inventory;
                if (inv.isEmpty()) selectedInvIndex = -1;
                else if (selectedInvIndex < 0 || selectedInvIndex >= inv.size()) selectedInvIndex = 0;
                autoPickNextTarget();
                rebuildWidgets();
            }
        }).dimensions(cx - 60, top + 4, 62, 18).build());

        int invCount = getLocalData().inventory.size();
        addDrawableChild(ButtonWidget.builder(Text.literal(page == 4 ? "§b§lИНВ (" + invCount + ")" : "Инв (" + invCount + ")"), b -> {
            if (!spinning && !upgradeSpinning) { page = 4; rebuildWidgets(); }
        }).dimensions(cx + 6, top + 4, 58, 18).build());

        addDrawableChild(ButtonWidget.builder(Text.literal(page == 5 ? "§b§lПРОФИЛЬ" : "Профиль"), b -> {
            if (!spinning && !upgradeSpinning) { page = 5; rebuildWidgets(); }
        }).dimensions(cx + 68, top + 4, 58, 18).build());

        if (page == 0) {
            int colWidth = 142;
            int gap = 6;
            int startX = cx - (colWidth * 3 + gap * 2) / 2;
            for (int i = 0; i < CaserCases.ALL_CASES.size(); i++) {
                CaserCases.CaseDef c = CaserCases.ALL_CASES.get(i);
                int col = i % 3;
                int row = i / 3;
                int bx = startX + col * (colWidth + gap);
                int by = top + 44 + row * 40;

                addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
                    selectedCase = c;
                    page = 1;
                    rebuildWidgets();
                }).dimensions(bx, by, colWidth, 34).build());
            }

            addDrawableChild(ButtonWidget.builder(Text.literal("§aПродать всё (+CAS)"), b -> {
                runCommand("caser sellall");
            }).dimensions(cx - 216, top + 214, 145, 22).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("§bПерейти в Апгрейд →"), b -> {
                page = 3;
                upgradeFinished = false;
                List<CaserMod.StoredItem> inv = getLocalData().inventory;
                if (!inv.isEmpty() && (selectedInvIndex < 0 || selectedInvIndex >= inv.size())) selectedInvIndex = 0;
                autoPickNextTarget();
                rebuildWidgets();
            }).dimensions(cx - 62, top + 214, 145, 22).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> close())
                    .dimensions(cx + 92, top + 214, 124, 22).build());

        } else if (page == 1) {
            int balance = getLocalBalance();
            boolean canAfford = balance >= selectedCase.price;

            ButtonWidget openBtn = ButtonWidget.builder(
                    Text.literal(canAfford
                            ? "§lОТКРЫТЬ ЗА " + selectedCase.price + " CAS"
                            : "НЕДОСТАТОЧНО CAS (" + selectedCase.price + ")"),
                    b -> startRoulette()
            ).dimensions(cx - 125, top + 178, 250, 26).build();
            openBtn.active = canAfford;
            addDrawableChild(openBtn);

            addDrawableChild(ButtonWidget.builder(Text.literal("← Назад к кейсам"), b -> {
                page = 0;
                rebuildWidgets();
            }).dimensions(cx - 80, top + 212, 160, 22).build());

        } else if (page == 2) {
            if (spinFinished && wonDrop != null) {
                addDrawableChild(ButtonWidget.builder(
                        Text.literal("§bВ инвентарь CASER (для апгрейда)"),
                        b -> {
                            runCommand("caser store " + selectedCase.id + " " + wonDropIndex);
                            page = 1;
                            rebuildWidgets();
                        }
                ).dimensions(cx - 210, top + 176, 204, 26).build());

                addDrawableChild(ButtonWidget.builder(
                        Text.literal("§aПродать за +" + wonDrop.sellPrice + " CAS"),
                        b -> {
                            runCommand("caser quicksell " + wonDrop.sellPrice);
                            page = 1;
                            rebuildWidgets();
                        }
                ).dimensions(cx + 6, top + 176, 204, 26).build());

                addDrawableChild(ButtonWidget.builder(Text.literal("Открыть ещё раз (" + selectedCase.price + " CAS)"), b -> {
                    if (getLocalBalance() >= selectedCase.price) {
                        startRoulette();
                    } else {
                        page = 1;
                        rebuildWidgets();
                    }
                }).dimensions(cx - 95, top + 210, 190, 22).build());
            }

        } else if (page == 3) {
            // === РЕЖИМ АПГРЕЙДА С ДВУМЯ ПРОКРУЧИВАЕМЫМИ СПИСКАМИ ===
            List<CaserMod.StoredItem> inv = getLocalData().inventory;
            int rowsVisible = 4;
            int listTopY = top + 128;
            int rowH = 20;

            // Кнопки прокрутки левого списка (Мои предметы)
            ButtonWidget leftUp = ButtonWidget.builder(Text.literal("▲"), b -> {
                if (leftListOffset > 0 && !upgradeSpinning) {
                    leftListOffset--;
                    rebuildWidgets();
                }
            }).dimensions(cx - 32, listTopY - 14, 18, 13).build();
            leftUp.active = leftListOffset > 0;
            addDrawableChild(leftUp);

            ButtonWidget leftDown = ButtonWidget.builder(Text.literal("▼"), b -> {
                if (leftListOffset + rowsVisible < inv.size() && !upgradeSpinning) {
                    leftListOffset++;
                    rebuildWidgets();
                }
            }).dimensions(cx - 12, listTopY - 14, 18, 13).build();
            leftDown.active = leftListOffset + rowsVisible < inv.size();
            addDrawableChild(leftDown);

            // Кликабельные строки левого списка (Мои предметы)
            for (int r = 0; r < rowsVisible; r++) {
                int idx = leftListOffset + r;
                if (idx < inv.size()) {
                    final int pickIdx = idx;
                    int ry = listTopY + r * rowH;
                    addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
                        if (!upgradeSpinning) {
                            selectedInvIndex = pickIdx;
                            upgradeFinished = false;
                            autoPickNextTarget();
                            rebuildWidgets();
                        }
                    }).dimensions(cx - 216, ry, 208, rowH - 1).build());
                }
            }

            // Кнопки прокрутки правого списка (Желаемые предметы)
            ButtonWidget rightUp = ButtonWidget.builder(Text.literal("▲"), b -> {
                if (rightListOffset > 0 && !upgradeSpinning) {
                    rightListOffset = Math.max(0, rightListOffset - 4);
                    rebuildWidgets();
                }
            }).dimensions(cx + 178, listTopY - 14, 18, 13).build();
            rightUp.active = rightListOffset > 0;
            addDrawableChild(rightUp);

            ButtonWidget rightDown = ButtonWidget.builder(Text.literal("▼"), b -> {
                if (rightListOffset + rowsVisible < allTargetOptions.size() && !upgradeSpinning) {
                    rightListOffset = Math.min(Math.max(0, allTargetOptions.size() - rowsVisible), rightListOffset + 4);
                    rebuildWidgets();
                }
            }).dimensions(cx + 198, listTopY - 14, 18, 13).build();
            rightDown.active = rightListOffset + rowsVisible < allTargetOptions.size();
            addDrawableChild(rightDown);

            // Кликабельные строки правого списка (Желаемые предметы)
            for (int r = 0; r < rowsVisible; r++) {
                int idx = rightListOffset + r;
                if (idx < allTargetOptions.size()) {
                    final int pickIdx = idx;
                    int ry = listTopY + r * rowH;
                    addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
                        if (!upgradeSpinning) {
                            selectedTargetOptionIdx = pickIdx;
                            upgradeFinished = false;
                            rebuildWidgets();
                        }
                    }).dimensions(cx + 8, ry, 208, rowH - 1).build());
                }
            }

            // Главная кнопка запуска апгрейда
            CaserCases.DropEntry myDrop = getSelectedMyDrop();
            CaserCases.DropEntry targetDrop = getSelectedTargetDrop();
            double chance = calcUpgradeChance(myDrop, targetDrop);

            ButtonWidget upgBtn = ButtonWidget.builder(
                    Text.literal(myDrop == null
                            ? "Сначала выбейте предмет из кейса!"
                            : (chance <= 0 ? "Выберите справа предмет дороже вашего!" : String.format("§lАПГРЕЙД (Шанс: %.1f%%)", chance))),
                    b -> startUpgrade(chance)
            ).dimensions(cx - 125, top + 214, 250, 24).build();
            upgBtn.active = (myDrop != null && chance > 0 && !upgradeSpinning);
            addDrawableChild(upgBtn);

        } else if (page == 4) {
            List<CaserMod.StoredItem> inv = getLocalData().inventory;
            int maxShow = Math.min(inv.size(), 6);
            for (int i = 0; i < maxShow; i++) {
                final int idx = i;
                int rowY = top + 48 + i * 26;
                addDrawableChild(ButtonWidget.builder(Text.literal("В мир"), b -> {
                    runCommand("caser withdraw " + idx);
                    rebuildWidgets();
                }).dimensions(cx + 68, rowY, 64, 20).build());

                addDrawableChild(ButtonWidget.builder(Text.literal("Продать"), b -> {
                    runCommand("caser sellinv " + idx);
                    rebuildWidgets();
                }).dimensions(cx + 136, rowY, 74, 20).build());
            }

            addDrawableChild(ButtonWidget.builder(Text.literal("← Назад к кейсам"), b -> {
                page = 0;
                rebuildWidgets();
            }).dimensions(cx - 80, top + 214, 160, 22).build());

        } else if (page == 5) {
            addDrawableChild(ButtonWidget.builder(Text.literal("← Назад к кейсам"), b -> {
                page = 0;
                rebuildWidgets();
            }).dimensions(cx - 80, top + 205, 160, 24).build());
        }
    }

    private void autoPickNextTarget() {
        CaserCases.DropEntry my = getSelectedMyDrop();
        if (my == null) return;
        for (int i = 0; i < allTargetOptions.size(); i++) {
            if (allTargetOptions.get(i).drop.sellPrice > my.sellPrice) {
                selectedTargetOptionIdx = i;
                rightListOffset = Math.max(0, Math.min(allTargetOptions.size() - 4, i));
                return;
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (page == 3 && !upgradeSpinning) {
            int cx = this.width / 2;
            int dir = verticalAmount > 0 ? -1 : 1;
            if (mouseX < cx) {
                List<CaserMod.StoredItem> inv = getLocalData().inventory;
                int maxOff = Math.max(0, inv.size() - 4);
                leftListOffset = Math.max(0, Math.min(maxOff, leftListOffset + dir));
                rebuildWidgets();
                return true;
            } else {
                int maxOff = Math.max(0, allTargetOptions.size() - 4);
                rightListOffset = Math.max(0, Math.min(maxOff, rightListOffset + dir * 2));
                rebuildWidgets();
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private CaserCases.DropEntry getSelectedMyDrop() {
        List<CaserMod.StoredItem> inv = getLocalData().inventory;
        if (selectedInvIndex >= 0 && selectedInvIndex < inv.size()) {
            return inv.get(selectedInvIndex).getDrop();
        }
        return null;
    }

    private CaserCases.DropEntry getSelectedTargetDrop() {
        if (selectedTargetOptionIdx >= 0 && selectedTargetOptionIdx < allTargetOptions.size()) {
            return allTargetOptions.get(selectedTargetOptionIdx).drop;
        }
        return allTargetOptions.get(0).drop;
    }

    private double calcUpgradeChance(CaserCases.DropEntry my, CaserCases.DropEntry target) {
        if (my == null || target == null || target.sellPrice <= my.sellPrice) return 0.0;
        double raw = ((double) my.sellPrice / (double) target.sellPrice) * 85.0;
        return Math.max(1.0, Math.min(80.0, raw));
    }

    private void startUpgrade(double chance) {
        CaserCases.DropEntry my = getSelectedMyDrop();
        if (my == null || chance <= 0) return;

        double roll = random.nextDouble() * 100.0;
        upgradeWon = roll <= chance;
        upgradeSpinning = true;
        upgradeFinished = false;
        upgradeProgress = 0f;

        if (upgradeWon) {
            upgradeTarget = (float) (Math.max(1.0, chance * (0.2 + random.nextDouble() * 0.6)));
        } else {
            upgradeTarget = (float) (Math.min(99.0, chance + (100.0 - chance) * (0.2 + random.nextDouble() * 0.6)));
        }
        rebuildWidgets();
    }

    private void startRoulette() {
        wonDrop = selectedCase.roll(random);
        wonDropIndex = selectedCase.drops.indexOf(wonDrop);

        runCommand("caser spend " + selectedCase.price + " " + wonDrop.name);

        rouletteStrip.clear();
        int winSlot = 28;
        for (int i = 0; i < 35; i++) {
            if (i == winSlot) {
                rouletteStrip.add(wonDrop);
            } else {
                rouletteStrip.add(selectedCase.roll(random));
            }
        }

        int slotWidth = 64;
        scrollOffset = 0f;
        targetOffset = winSlot * slotWidth + random.nextInt(36) - 18;
        spinning = true;
        spinFinished = false;
        lastTickSlot = -1;
        page = 2;
        rebuildWidgets();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);

        int cx = this.width / 2;
        int top = Math.max(10, (this.height - 266) / 2);

        context.fill(cx - 226, top - 4, cx + 226, top + 244, BG_MAIN);
        context.fill(cx - 226, top - 4, cx + 226, top + 26, BG_HEADER);
        context.drawBorder(cx - 226, top - 4, 452, 248, ACCENT_CYAN);
        context.fill(cx - 226, top + 26, cx + 226, top + 27, ACCENT_BLUE);

        context.drawTextWithShadow(this.textRenderer, Text.literal("§b§lCASER§f.MC"), cx - 216, top + 9, 0xFFFFFF);
        String balText = "§a● " + getLocalBalance() + " CAS";
        context.drawTextWithShadow(this.textRenderer, Text.literal(balText), cx + 216 - this.textRenderer.getWidth(balText), top + 9, 0x22C55E);

        RegistryWrapper.WrapperLookup registries = getRegistries();

        if (page == 0) {
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§f§lКЕЙСЫ MINECRAFT §7— Выберите кейс:"), cx, top + 31, 0xFFFFFF);
            int colWidth = 142;
            int gap = 6;
            int startX = cx - (colWidth * 3 + gap * 2) / 2;

            for (int i = 0; i < CaserCases.ALL_CASES.size(); i++) {
                CaserCases.CaseDef c = CaserCases.ALL_CASES.get(i);
                int col = i % 3;
                int row = i / 3;
                int bx = startX + col * (colWidth + gap);
                int by = top + 44 + row * 40;

                context.drawBorder(bx, by, colWidth, 34, ACCENT_BLUE);
                context.drawItem(c.icon.getDefaultStack(), bx + 6, by + 9);
                context.drawTextWithShadow(this.textRenderer, Text.literal("§f§l" + c.name), bx + 28, by + 7, 0xFFFFFF);
                context.drawTextWithShadow(this.textRenderer, Text.literal("§b" + c.price + " CAS"), bx + 28, by + 19, 0x38BDF8);
            }

        } else if (page == 1) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.literal("§b§l" + selectedCase.name + " §f— Содержимое кейса:"), cx, top + 32, 0xFFFFFF);

            int itemBoxWidth = 68;
            int totalW = selectedCase.drops.size() * (itemBoxWidth + 4);
            int startX = cx - totalW / 2;

            for (int i = 0; i < selectedCase.drops.size(); i++) {
                CaserCases.DropEntry d = selectedCase.drops.get(i);
                int bx = startX + i * (itemBoxWidth + 4);
                int by = top + 50;

                context.fill(bx, by, bx + itemBoxWidth, by + 112, BG_CARD);
                context.drawBorder(bx, by, itemBoxWidth, 112, d.rarity.color);
                context.fill(bx, by + 107, bx + itemBoxWidth, by + 112, d.rarity.color);

                ItemStack stack = d.createStack(registries);
                context.drawItem(stack, bx + 26, by + 14);
                context.drawItemInSlot(this.textRenderer, stack, bx + 26, by + 14);
                drawWrappedTitle(context, d.name, bx + itemBoxWidth / 2, by + 40);

                context.drawCenteredTextWithShadow(this.textRenderer,
                        Text.literal("§a" + d.sellPrice + " CAS"), bx + itemBoxWidth / 2, by + 88, 0x22C55E);
            }

        } else if (page == 2) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.literal("§b§lОткрытие кейса: §f" + selectedCase.name), cx, top + 32, 0xFFFFFF);

            if (spinning) {
                float diff = targetOffset - scrollOffset;
                if (diff > 0.35f) {
                    scrollOffset += Math.max(0.4f, diff * 0.055f);
                    int currentSlot = (int) (scrollOffset / 64f);
                    if (currentSlot != lastTickSlot) {
                        lastTickSlot = currentSlot;
                        if (MinecraftClient.getInstance().player != null) {
                            MinecraftClient.getInstance().player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.4f, 1.4f);
                        }
                    }
                } else {
                    scrollOffset = targetOffset;
                    spinning = false;
                    spinFinished = true;
                    if (MinecraftClient.getInstance().player != null) {
                        MinecraftClient.getInstance().player.playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 0.8f, 1.1f);
                    }
                    rebuildWidgets();
                }
            }

            int boxLeft = cx - 200;
            int boxRight = cx + 200;
            int boxTop = top + 50;
            int boxBottom = top + 136;

            context.enableScissor(boxLeft, boxTop, boxRight, boxBottom);
            context.fill(boxLeft, boxTop, boxRight, boxBottom, 0xFF151E33);

            int slotWidth = 64;
            for (int i = 0; i < rouletteStrip.size(); i++) {
                CaserCases.DropEntry d = rouletteStrip.get(i);
                int sx = Math.round(cx - 30 + i * slotWidth - scrollOffset);
                if (sx + 60 < boxLeft || sx > boxRight) continue;

                context.fill(sx, boxTop + 5, sx + 60, boxBottom - 5, BG_CARD);
                context.drawBorder(sx, boxTop + 5, 60, 76, d.rarity.color);
                context.fill(sx, boxBottom - 10, sx + 60, boxBottom - 5, d.rarity.color);

                ItemStack stack = d.createStack(registries);
                context.drawItem(stack, sx + 22, boxTop + 14);
                context.drawItemInSlot(this.textRenderer, stack, sx + 22, boxTop + 14);
                drawWrappedTitle(context, d.name, sx + 30, boxTop + 38);
            }

            context.fill(cx - 1, boxTop, cx + 1, boxBottom, 0xFF38BDF8);
            context.disableScissor();
            context.drawBorder(boxLeft, boxTop, 400, 86, ACCENT_CYAN);

            if (spinFinished && wonDrop != null) {
                context.drawCenteredTextWithShadow(this.textRenderer,
                        Text.literal("§aВыпало: §f§l" + wonDrop.name + " §7(" + wonDrop.rarity.title + ")"),
                        cx, top + 148, 0xFFFFFF);
            }

        } else if (page == 3) {
            // === ОТРИСОВКА ЭКРАНА АПГРЕЙДА С ДВУМЯ СПИСКАМИ ===
            CaserCases.DropEntry myDrop = getSelectedMyDrop();
            CaserCases.DropEntry targetDrop = getSelectedTargetDrop();
            double chance = calcUpgradeChance(myDrop, targetDrop);

            // Верхние плашки выбранных предметов (слева и справа)
            context.fill(cx - 216, top + 32, cx - 8, top + 86, BG_CARD);
            context.drawBorder(cx - 216, top + 32, 208, 54, myDrop != null ? myDrop.rarity.color : ACCENT_BLUE);
            if (myDrop != null) {
                ItemStack s1 = myDrop.createStack(registries);
                context.drawItem(s1, cx - 208, top + 48);
                context.drawTextWithShadow(this.textRenderer, Text.literal("§7Ваш предмет:"), cx - 184, top + 38, 0x94A3B8);
                context.drawTextWithShadow(this.textRenderer, Text.literal("§f§l" + shorten(myDrop.name, 20)), cx - 184, top + 50, 0xFFFFFF);
                context.drawTextWithShadow(this.textRenderer, Text.literal("§a" + myDrop.sellPrice + " CAS"), cx - 184, top + 63, 0x22C55E);
            } else {
                context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§cВаш инвентарь CASER пуст"), cx - 112, top + 54, 0xFF6666);
            }

            context.fill(cx + 8, top + 32, cx + 216, top + 86, BG_CARD);
            context.drawBorder(cx + 8, top + 32, 208, 54, targetDrop.rarity.color);
            ItemStack s2 = targetDrop.createStack(registries);
            context.drawItem(s2, cx + 16, top + 48);
            context.drawTextWithShadow(this.textRenderer, Text.literal("§7Цель апгрейда:"), cx + 40, top + 38, 0x94A3B8);
            context.drawTextWithShadow(this.textRenderer, Text.literal("§f§l" + shorten(targetDrop.name, 20)), cx + 40, top + 50, 0xFFFFFF);
            context.drawTextWithShadow(this.textRenderer, Text.literal("§b" + targetDrop.sellPrice + " CAS"), cx + 40, top + 63, 0x38BDF8);

            // Полоска шанса апгрейда по центру
            int barX = cx - 180;
            int barY = top + 93;
            int barW = 360;
            context.fill(barX, barY, barX + barW, barY + 7, 0xFFEF4444);
            int greenW = (int) Math.round(barW * (chance / 100.0));
            context.fill(barX, barY, barX + greenW, barY + 7, ACCENT_GREEN);
            context.drawBorder(barX - 1, barY - 1, barW + 2, 9, ACCENT_BLUE);

            if (upgradeSpinning) {
                float diff = (upgradeTarget + 200f) - upgradeProgress;
                if (diff > 0.5f) {
                    upgradeProgress += Math.max(0.8f, diff * 0.06f);
                } else {
                    upgradeSpinning = false;
                    upgradeFinished = true;
                    TargetOption pickedOpt = allTargetOptions.get(selectedTargetOptionIdx);
                    runCommand("caser upgrade " + selectedInvIndex + " " + pickedOpt.caseId + " " + pickedOpt.dropIndex + " " + (upgradeWon ? 1 : 0));
                    if (MinecraftClient.getInstance().player != null) {
                        MinecraftClient.getInstance().player.playSound(
                                upgradeWon ? SoundEvents.ENTITY_PLAYER_LEVELUP : SoundEvents.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
                    }
                    int newSize = Math.max(0, getLocalData().inventory.size() - 1);
                    selectedInvIndex = newSize == 0 ? -1 : 0;
                    leftListOffset = 0;
                    rebuildWidgets();
                }
            }

            float cursorPercent = upgradeSpinning ? (upgradeProgress % 100f) : (upgradeFinished ? upgradeTarget : 0f);
            if (upgradeSpinning || upgradeFinished) {
                int markerX = barX + (int) Math.round(barW * (cursorPercent / 100.0));
                context.fill(markerX - 1, barY - 3, markerX + 2, barY + 10, 0xFFFFFFFF);
            }

            if (upgradeFinished) {
                context.drawCenteredTextWithShadow(this.textRenderer,
                        Text.literal(upgradeWon ? "§a§lУСПЕХ! Предмет добавлен в Инв CASER!" : "§c§lНЕУДАЧА! Предмет сгорел..."),
                        cx, top + 103, 0xFFFFFF);
            }

            // Заголовки двух списков выбора
            int listTopY = top + 128;
            int rowsVisible = 4;
            int rowH = 20;

            context.drawTextWithShadow(this.textRenderer, Text.literal("§f§lМои предметы:"), cx - 216, listTopY - 11, 0xFFFFFF);
            context.drawTextWithShadow(this.textRenderer, Text.literal("§f§lВыбрать цель:"), cx + 8, listTopY - 11, 0xFFFFFF);

            // Отрисовка левого списка (Мои предметы)
            List<CaserMod.StoredItem> inv = getLocalData().inventory;
            if (inv.isEmpty()) {
                context.fill(cx - 216, listTopY, cx - 8, listTopY + rowsVisible * rowH, BG_ROW);
                context.drawBorder(cx - 216, listTopY, 208, rowsVisible * rowH, ACCENT_BLUE);
                context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§7Нет предметов"), cx - 112, listTopY + 35, 0x94A3B8);
            } else {
                for (int r = 0; r < rowsVisible; r++) {
                    int idx = leftListOffset + r;
                    int ry = listTopY + r * rowH;
                    if (idx < inv.size()) {
                        CaserCases.DropEntry d = inv.get(idx).getDrop();
                        if (d == null) continue;
                        boolean isSel = (idx == selectedInvIndex);
                        context.fill(cx - 216, ry, cx - 8, ry + rowH - 1, isSel ? BG_ROW_SEL : BG_ROW);
                        context.drawBorder(cx - 216, ry, 208, rowH - 1, isSel ? ACCENT_CYAN : d.rarity.color);
                        context.drawItem(d.createStack(registries), cx - 213, ry + 1);
                        context.drawTextWithShadow(this.textRenderer,
                                Text.literal((isSel ? "§b▶ " : "§f") + shorten(d.name, 16)), cx - 194, ry + 6, 0xFFFFFF);
                        String priceStr = "§a" + d.sellPrice;
                        context.drawTextWithShadow(this.textRenderer,
                                Text.literal(priceStr), cx - 13 - this.textRenderer.getWidth(priceStr), ry + 6, 0x22C55E);
                    }
                }
            }

            // Отрисовка правого списка (Все желаемые предметы, отсортированные по цене)
            for (int r = 0; r < rowsVisible; r++) {
                int idx = rightListOffset + r;
                int ry = listTopY + r * rowH;
                if (idx < allTargetOptions.size()) {
                    TargetOption opt = allTargetOptions.get(idx);
                    CaserCases.DropEntry d = opt.drop;
                    boolean isSel = (idx == selectedTargetOptionIdx);
                    boolean tooCheap = (myDrop != null && d.sellPrice <= myDrop.sellPrice);

                    context.fill(cx + 8, ry, cx + 216, ry + rowH - 1, isSel ? BG_ROW_SEL : BG_ROW);
                    context.drawBorder(cx + 8, ry, 208, rowH - 1, isSel ? ACCENT_CYAN : d.rarity.color);
                    context.drawItem(d.createStack(registries), cx + 11, ry + 1);

                    String nameColor = tooCheap ? "§8" : (isSel ? "§b▶ " : "§f");
                    context.drawTextWithShadow(this.textRenderer,
                            Text.literal(nameColor + shorten(d.name, 16)), cx + 30, ry + 6, 0xFFFFFF);

                    String priceStr = (tooCheap ? "§8" : "§b") + d.sellPrice;
                    context.drawTextWithShadow(this.textRenderer,
                            Text.literal(priceStr), cx + 211 - this.textRenderer.getWidth(priceStr), ry + 6, 0x38BDF8);
                }
            }

        } else if (page == 4) {
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§b§lИНВЕНТАРЬ CASER §7(Для апгрейдов или вывода в игру)"), cx, top + 32, 0xFFFFFF);
            List<CaserMod.StoredItem> inv = getLocalData().inventory;
            if (inv.isEmpty()) {
                context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§7Ваш инвентарь CASER пуст. Выбейте предметы из кейсов!"), cx, top + 100, 0xCCCCCC);
            } else {
                int maxShow = Math.min(inv.size(), 6);
                for (int i = 0; i < maxShow; i++) {
                    CaserCases.DropEntry d = inv.get(i).getDrop();
                    if (d == null) continue;
                    int rowY = top + 48 + i * 26;
                    context.fill(cx - 210, rowY, cx + 64, rowY + 20, BG_CARD);
                    context.drawBorder(cx - 210, rowY, 274, 20, d.rarity.color);
                    context.drawItem(d.createStack(registries), cx - 206, rowY + 2);
                    context.drawTextWithShadow(this.textRenderer, Text.literal("§f" + d.name + " §7(§a" + d.sellPrice + " CAS§7)"), cx - 186, rowY + 6, 0xFFFFFF);
                }
            }

        } else if (page == 5) {
            CaserMod.PlayerData data = getLocalData();
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§b§lПРОФИЛЬ И СТАТИСТИКА"), cx, top + 34, 0xFFFFFF);
            context.fill(cx - 160, top + 54, cx + 160, top + 170, BG_CARD);
            context.drawBorder(cx - 160, top + 54, 320, 116, ACCENT_CYAN);

            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§fБаланс: §a§l" + data.balance + " CAS"), cx, top + 68, 0xFFFFFF);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§fОткрыто кейсов: §b" + data.casesOpened), cx, top + 88, 0xFFFFFF);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§fСделано апгрейдов: §e" + data.upgradesDone), cx, top + 108, 0xFFFFFF);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§fПотрачено всего: §c" + data.totalSpent + " CAS"), cx, top + 128, 0xFFFFFF);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§fПоследний топ-дроп: §d" + data.bestDrop), cx, top + 148, 0xFFFFFF);
        }
    }

    private void drawWrappedTitle(DrawContext context, String text, int centerX, int startY) {
        String[] words = text.split(" ");
        if (words.length <= 1) {
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(text), centerX, startY + 5, 0xFFFFFF);
        } else {
            String line1 = words[0];
            StringBuilder line2 = new StringBuilder();
            for (int i = 1; i < words.length; i++) {
                if (i > 1) line2.append(" ");
                line2.append(words[i]);
            }
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(line1), centerX, startY, 0xFFFFFF);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(line2.toString()), centerX, startY + 11, 0xE2E8F0);
        }
    }

    private String shorten(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + ".";
    }

    private RegistryWrapper.WrapperLookup getRegistries() {
        if (MinecraftClient.getInstance().world != null) {
            return MinecraftClient.getInstance().world.getRegistryManager();
        }
        return null;
    }

    private int getLocalBalance() {
        return getLocalData().balance;
    }

    private CaserMod.PlayerData getLocalData() {
        if (MinecraftClient.getInstance().player != null) {
            return CaserMod.getData(MinecraftClient.getInstance().player.getUuid());
        }
        return new CaserMod.PlayerData();
    }

    private void runCommand(String cmd) {
        if (MinecraftClient.getInstance().player != null) {
            MinecraftClient.getInstance().player.networkHandler.sendChatCommand(cmd);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
