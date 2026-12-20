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
import java.util.List;
import java.util.Random;

public class CaserScreen extends Screen {
    // 0 = Кейсы (12 шт), 1 = Просмотр кейса, 2 = Рулетка кейса, 3 = Апгрейды, 4 = Инвентарь CASER, 5 = Профиль
    private int page = 0;
    private CaserCases.CaseDef selectedCase = CaserCases.ALL_CASES.get(0);

    // Рулетка кейса
    private final List<CaserCases.DropEntry> rouletteStrip = new ArrayList<>();
    private CaserCases.DropEntry wonDrop = null;
    private int wonDropIndex = 0;
    private float scrollOffset = 0f;
    private float targetOffset = 0f;
    private boolean spinning = false;
    private boolean spinFinished = false;
    private int lastTickSlot = -1;

    // Апгрейды
    private int selectedInvIndex = -1;
    private int selectedTargetCaseIdx = 5;
    private int selectedTargetDropIdx = 3;
    private boolean upgradeSpinning = false;
    private boolean upgradeFinished = false;
    private boolean upgradeWon = false;
    private float upgradeProgress = 0f;
    private float upgradeTarget = 0f;

    private final Random random = new Random();

    // Яркая тёмно-синяя палитра в стиле CASER (без наград)
    private static final int BG_MAIN = 0xEA182238;      // Яркий насыщенный тёмно-синий фон
    private static final int BG_HEADER = 0xFF212F4D;    // Яркая шапка
    private static final int BG_CARD = 0xEE263556;      // Карточки предметов
    private static final int ACCENT_CYAN = 0xFF38BDF8;  // Неоново-голубой акцент
    private static final int ACCENT_BLUE = 0xFF60A5FA;  // Светло-синий акцент
    private static final int ACCENT_GREEN = 0xFF22C55E; // Ярко-зелёный (баланс / победа)

    public CaserScreen() {
        super(Text.literal("CASER Minecraft"));
    }

    @Override
    protected void init() {
        super.init();
        rebuildWidgets();
    }

    private void rebuildWidgets() {
        clearChildren();
        int cx = this.width / 2;
        int top = Math.max(14, (this.height - 246) / 2);

        // Верхняя панель навигации: Кейсы | Апгрейд | Инвентарь | Профиль (награды убраны)
        addDrawableChild(ButtonWidget.builder(Text.literal(page <= 2 ? "§b§lКЕЙСЫ" : "Кейсы"), b -> {
            if (!spinning && !upgradeSpinning) { page = 0; rebuildWidgets(); }
        }).dimensions(cx - 118, top + 4, 54, 18).build());

        addDrawableChild(ButtonWidget.builder(Text.literal(page == 3 ? "§b§lАПГРЕЙД" : "Апгрейд"), b -> {
            if (!spinning && !upgradeSpinning) {
                page = 3;
                upgradeFinished = false;
                if (getLocalData().inventory.isEmpty()) selectedInvIndex = -1;
                else if (selectedInvIndex < 0 || selectedInvIndex >= getLocalData().inventory.size()) selectedInvIndex = 0;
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
                int by = top + 42 + row * 38;

                addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
                    selectedCase = c;
                    page = 1;
                    rebuildWidgets();
                }).dimensions(bx, by, colWidth, 32).build());
            }

            addDrawableChild(ButtonWidget.builder(Text.literal("§aПродать всё (+CAS)"), b -> {
                runCommand("caser sellall");
            }).dimensions(cx - 216, top + 202, 145, 22).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("§bПерейти в Апгрейд →"), b -> {
                page = 3;
                rebuildWidgets();
            }).dimensions(cx - 62, top + 202, 145, 22).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> close())
                    .dimensions(cx + 92, top + 202, 124, 22).build());

        } else if (page == 1) {
            int balance = getLocalBalance();
            boolean canAfford = balance >= selectedCase.price;

            ButtonWidget openBtn = ButtonWidget.builder(
                    Text.literal(canAfford
                            ? "§lОТКРЫТЬ ЗА " + selectedCase.price + " CAS"
                            : "НЕДОСТАТОЧНО CAS (" + selectedCase.price + ")"),
                    b -> startRoulette()
            ).dimensions(cx - 125, top + 170, 250, 26).build();
            openBtn.active = canAfford;
            addDrawableChild(openBtn);

            addDrawableChild(ButtonWidget.builder(Text.literal("← Назад к кейсам"), b -> {
                page = 0;
                rebuildWidgets();
            }).dimensions(cx - 80, top + 202, 160, 22).build());

        } else if (page == 2) {
            if (spinFinished && wonDrop != null) {
                addDrawableChild(ButtonWidget.builder(
                        Text.literal("§bВ инвентарь CASER (для апгрейда)"),
                        b -> {
                            runCommand("caser store " + selectedCase.id + " " + wonDropIndex);
                            page = 1;
                            rebuildWidgets();
                        }
                ).dimensions(cx - 210, top + 168, 204, 26).build());

                addDrawableChild(ButtonWidget.builder(
                        Text.literal("§aПродать за +" + wonDrop.sellPrice + " CAS"),
                        b -> {
                            runCommand("caser quicksell " + wonDrop.sellPrice);
                            page = 1;
                            rebuildWidgets();
                        }
                ).dimensions(cx + 6, top + 168, 204, 26).build());

                addDrawableChild(ButtonWidget.builder(Text.literal("Открыть ещё раз (" + selectedCase.price + " CAS)"), b -> {
                    if (getLocalBalance() >= selectedCase.price) {
                        startRoulette();
                    } else {
                        page = 1;
                        rebuildWidgets();
                    }
                }).dimensions(cx - 95, top + 200, 190, 22).build());
            }

        } else if (page == 3) {
            List<CaserMod.StoredItem> inv = getLocalData().inventory;

            addDrawableChild(ButtonWidget.builder(Text.literal("< Свой предмет"), b -> {
                if (!inv.isEmpty() && !upgradeSpinning) {
                    selectedInvIndex = (selectedInvIndex - 1 + inv.size()) % inv.size();
                    upgradeFinished = false;
                    rebuildWidgets();
                }
            }).dimensions(cx - 212, top + 136, 98, 20).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("Свой предмет >"), b -> {
                if (!inv.isEmpty() && !upgradeSpinning) {
                    selectedInvIndex = (selectedInvIndex + 1) % inv.size();
                    upgradeFinished = false;
                    rebuildWidgets();
                }
            }).dimensions(cx - 110, top + 136, 98, 20).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("< Желаемый"), b -> {
                if (!upgradeSpinning) {
                    cycleTargetDrop(-1);
                    upgradeFinished = false;
                    rebuildWidgets();
                }
            }).dimensions(cx + 12, top + 136, 98, 20).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("Желаемый >"), b -> {
                if (!upgradeSpinning) {
                    cycleTargetDrop(1);
                    upgradeFinished = false;
                    rebuildWidgets();
                }
            }).dimensions(cx + 114, top + 136, 98, 20).build());

            CaserCases.DropEntry myDrop = getSelectedMyDrop();
            CaserCases.DropEntry targetDrop = getSelectedTargetDrop();
            double chance = calcUpgradeChance(myDrop, targetDrop);

            ButtonWidget upgBtn = ButtonWidget.builder(
                    Text.literal(myDrop == null
                            ? "Сначала выбейте предмет из кейса!"
                            : (chance <= 0 ? "Выберите предмет дороже вашего!" : String.format("§lАПГРЕЙД (Шанс: %.1f%%)", chance))),
                    b -> startUpgrade(chance)
            ).dimensions(cx - 125, top + 168, 250, 26).build();
            upgBtn.active = (myDrop != null && chance > 0 && !upgradeSpinning);
            addDrawableChild(upgBtn);

            addDrawableChild(ButtonWidget.builder(Text.literal("← К кейсам"), b -> {
                if (!upgradeSpinning) { page = 0; rebuildWidgets(); }
            }).dimensions(cx - 75, top + 200, 150, 22).build());

        } else if (page == 4) {
            List<CaserMod.StoredItem> inv = getLocalData().inventory;
            int maxShow = Math.min(inv.size(), 6);
            for (int i = 0; i < maxShow; i++) {
                final int idx = i;
                int rowY = top + 46 + i * 25;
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
            }).dimensions(cx - 80, top + 202, 160, 22).build());

        } else if (page == 5) {
            addDrawableChild(ButtonWidget.builder(Text.literal("← Назад к кейсам"), b -> {
                page = 0;
                rebuildWidgets();
            }).dimensions(cx - 80, top + 195, 160, 24).build());
        }
    }

    private void cycleTargetDrop(int dir) {
        int totalCases = CaserCases.ALL_CASES.size();
        selectedTargetDropIdx += dir;
        if (selectedTargetDropIdx >= 6) {
            selectedTargetDropIdx = 0;
            selectedTargetCaseIdx = (selectedTargetCaseIdx + 1) % totalCases;
        } else if (selectedTargetDropIdx < 0) {
            selectedTargetDropIdx = 5;
            selectedTargetCaseIdx = (selectedTargetCaseIdx - 1 + totalCases) % totalCases;
        }
    }

    private CaserCases.DropEntry getSelectedMyDrop() {
        List<CaserMod.StoredItem> inv = getLocalData().inventory;
        if (selectedInvIndex >= 0 && selectedInvIndex < inv.size()) {
            return inv.get(selectedInvIndex).getDrop();
        }
        return null;
    }

    private CaserCases.DropEntry getSelectedTargetDrop() {
        return CaserCases.ALL_CASES.get(selectedTargetCaseIdx).drops.get(selectedTargetDropIdx);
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
        int top = Math.max(14, (this.height - 246) / 2);

        context.fill(cx - 226, top - 4, cx + 226, top + 234, BG_MAIN);
        context.fill(cx - 226, top - 4, cx + 226, top + 26, BG_HEADER);
        context.drawBorder(cx - 226, top - 4, 452, 238, ACCENT_CYAN);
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
                int by = top + 42 + row * 38;

                context.drawBorder(bx, by, colWidth, 32, ACCENT_BLUE);
                context.drawItem(c.icon.getDefaultStack(), bx + 6, by + 8);
                context.drawTextWithShadow(this.textRenderer, Text.literal("§f§l" + c.name), bx + 28, by + 6, 0xFFFFFF);
                context.drawTextWithShadow(this.textRenderer, Text.literal("§b" + c.price + " CAS"), bx + 28, by + 18, 0x38BDF8);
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
                int by = top + 48;

                context.fill(bx, by, bx + itemBoxWidth, by + 106, BG_CARD);
                context.drawBorder(bx, by, itemBoxWidth, 106, d.rarity.color);
                context.fill(bx, by + 101, bx + itemBoxWidth, by + 106, d.rarity.color);

                ItemStack stack = d.createStack(registries);
                context.drawItem(stack, bx + 26, by + 12);
                context.drawItemInSlot(this.textRenderer, stack, bx + 26, by + 12);
                drawWrappedTitle(context, d.name, bx + itemBoxWidth / 2, by + 38);

                context.drawCenteredTextWithShadow(this.textRenderer,
                        Text.literal("§a" + d.sellPrice + " CAS"), bx + itemBoxWidth / 2, by + 84, 0x22C55E);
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
            int boxTop = top + 48;
            int boxBottom = top + 132;

            context.enableScissor(boxLeft, boxTop, boxRight, boxBottom);
            context.fill(boxLeft, boxTop, boxRight, boxBottom, 0xFF151E33);

            int slotWidth = 64;
            for (int i = 0; i < rouletteStrip.size(); i++) {
                CaserCases.DropEntry d = rouletteStrip.get(i);
                int sx = Math.round(cx - 30 + i * slotWidth - scrollOffset);
                if (sx + 60 < boxLeft || sx > boxRight) continue;

                context.fill(sx, boxTop + 5, sx + 60, boxBottom - 5, BG_CARD);
                context.drawBorder(sx, boxTop + 5, 60, 74, d.rarity.color);
                context.fill(sx, boxBottom - 10, sx + 60, boxBottom - 5, d.rarity.color);

                ItemStack stack = d.createStack(registries);
                context.drawItem(stack, sx + 22, boxTop + 14);
                context.drawItemInSlot(this.textRenderer, stack, sx + 22, boxTop + 14);
                drawWrappedTitle(context, d.name, sx + 30, boxTop + 38);
            }

            context.fill(cx - 1, boxTop, cx + 1, boxBottom, 0xFF38BDF8);
            context.disableScissor();
            context.drawBorder(boxLeft, boxTop, 400, 84, ACCENT_CYAN);

            if (spinFinished && wonDrop != null) {
                context.drawCenteredTextWithShadow(this.textRenderer,
                        Text.literal("§aВыпало: §f§l" + wonDrop.name + " §7(" + wonDrop.rarity.title + ")"),
                        cx, top + 144, 0xFFFFFF);
            }

        } else if (page == 3) {
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§b§lАПГРЕЙД ПРЕДМЕТОВ"), cx, top + 31, 0xFFFFFF);

            CaserCases.DropEntry myDrop = getSelectedMyDrop();
            CaserCases.DropEntry targetDrop = getSelectedTargetDrop();
            double chance = calcUpgradeChance(myDrop, targetDrop);

            context.fill(cx - 212, top + 45, cx - 12, top + 131, BG_CARD);
            context.drawBorder(cx - 212, top + 45, 200, 86, myDrop != null ? myDrop.rarity.color : ACCENT_BLUE);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§7Ваш предмет:"), cx - 112, top + 51, 0xCCCCCC);
            if (myDrop != null) {
                ItemStack s1 = myDrop.createStack(registries);
                context.drawItem(s1, cx - 120, top + 66);
                context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§f" + myDrop.name), cx - 112, top + 90, 0xFFFFFF);
                context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§a" + myDrop.sellPrice + " CAS"), cx - 112, top + 106, 0x22C55E);
            } else {
                context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§cПусто (откройте кейс)"), cx - 112, top + 82, 0xFF6666);
            }

            context.fill(cx + 12, top + 45, cx + 212, top + 131, BG_CARD);
            context.drawBorder(cx + 12, top + 45, 200, 86, targetDrop.rarity.color);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§7Желаемый предмет:"), cx + 112, top + 51, 0xCCCCCC);
            ItemStack s2 = targetDrop.createStack(registries);
            context.drawItem(s2, cx + 104, top + 66);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§f" + targetDrop.name), cx + 112, top + 90, 0xFFFFFF);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§b" + targetDrop.sellPrice + " CAS"), cx + 112, top + 106, 0x38BDF8);

            int barX = cx - 150;
            int barY = top + 158;
            int barW = 300;
            context.fill(barX, barY, barX + barW, barY + 6, 0xFFEF4444);
            int greenW = (int) Math.round(barW * (chance / 100.0));
            context.fill(barX, barY, barX + greenW, barY + 6, ACCENT_GREEN);

            if (upgradeSpinning) {
                float diff = (upgradeTarget + 200f) - upgradeProgress;
                if (diff > 0.5f) {
                    upgradeProgress += Math.max(0.8f, diff * 0.06f);
                } else {
                    upgradeSpinning = false;
                    upgradeFinished = true;
                    CaserCases.CaseDef tc = CaserCases.ALL_CASES.get(selectedTargetCaseIdx);
                    runCommand("caser upgrade " + selectedInvIndex + " " + tc.id + " " + selectedTargetDropIdx + " " + (upgradeWon ? 1 : 0));
                    if (MinecraftClient.getInstance().player != null) {
                        MinecraftClient.getInstance().player.playSound(
                                upgradeWon ? SoundEvents.ENTITY_PLAYER_LEVELUP : SoundEvents.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
                    }
                    selectedInvIndex = getLocalData().inventory.isEmpty() ? -1 : 0;
                    rebuildWidgets();
                }
            }

            float cursorPercent = upgradeSpinning ? (upgradeProgress % 100f) : (upgradeFinished ? upgradeTarget : 0f);
            if (upgradeSpinning || upgradeFinished) {
                int markerX = barX + (int) Math.round(barW * (cursorPercent / 100.0));
                context.fill(markerX - 1, barY - 2, markerX + 2, barY + 8, 0xFFFFFFFF);
            }

            if (upgradeFinished) {
                context.drawCenteredTextWithShadow(this.textRenderer,
                        Text.literal(upgradeWon ? "§a§lУСПЕШНЫЙ АПГРЕЙД! Предмет добавлен в Инв CASER!" : "§c§lНЕУДАЧА! Предмет сгорел..."),
                        cx, top + 146, 0xFFFFFF);
            }

        } else if (page == 4) {
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§b§lИНВЕНТАРЬ CASER §7(Для апгрейдов или вывода в игру)"), cx, top + 31, 0xFFFFFF);
            List<CaserMod.StoredItem> inv = getLocalData().inventory;
            if (inv.isEmpty()) {
                context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§7Ваш инвентарь CASER пуст. Выбейте предметы из кейсов!"), cx, top + 95, 0xCCCCCC);
            } else {
                int maxShow = Math.min(inv.size(), 6);
                for (int i = 0; i < maxShow; i++) {
                    CaserCases.DropEntry d = inv.get(i).getDrop();
                    if (d == null) continue;
                    int rowY = top + 46 + i * 25;
                    context.fill(cx - 210, rowY, cx + 64, rowY + 20, BG_CARD);
                    context.drawBorder(cx - 210, rowY, 274, 20, d.rarity.color);
                    context.drawItem(d.createStack(registries), cx - 206, rowY + 2);
                    context.drawTextWithShadow(this.textRenderer, Text.literal("§f" + d.name + " §7(§a" + d.sellPrice + " CAS§7)"), cx - 186, rowY + 6, 0xFFFFFF);
                }
            }

        } else if (page == 5) {
            CaserMod.PlayerData data = getLocalData();
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§b§lПРОФИЛЬ И СТАТИСТИКА"), cx, top + 34, 0xFFFFFF);
            context.fill(cx - 160, top + 52, cx + 160, top + 165, BG_CARD);
            context.drawBorder(cx - 160, top + 52, 320, 113, ACCENT_CYAN);

            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§fБаланс: §a§l" + data.balance + " CAS"), cx, top + 66, 0xFFFFFF);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§fОткрыто кейсов: §b" + data.casesOpened), cx, top + 86, 0xFFFFFF);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§fСделано апгрейдов: §e" + data.upgradesDone), cx, top + 106, 0xFFFFFF);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§fПотрачено всего: §c" + data.totalSpent + " CAS"), cx, top + 126, 0xFFFFFF);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§fПоследний топ-дроп: §d" + data.bestDrop), cx, top + 146, 0xFFFFFF);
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
    }
}
