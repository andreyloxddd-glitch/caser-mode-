package ru.caser.minecraft;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class CaserScreen extends Screen {
    private int page = 0;
    private CaserCases.CaseDef selectedCase = CaserCases.ALL_CASES.get(0);

    private final List<CaserCases.DropEntry> rouletteStrip = new ArrayList<>();
    private CaserCases.DropEntry wonDrop = null;
    private int wonDropIndex = 0;
    private float scrollOffset = 0f;
    private float targetOffset = 0f;
    private boolean spinning = false;
    private boolean spinFinished = false;
    private int lastTickSlot = -1;

    private final Random random = new Random();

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
        int top = Math.max(20, (this.height - 230) / 2);

        if (page == 0) {
            int colWidth = 135;
            int startX = cx - (colWidth * 3 + 10) / 2;
            for (int i = 0; i < CaserCases.ALL_CASES.size(); i++) {
                CaserCases.CaseDef c = CaserCases.ALL_CASES.get(i);
                int col = i % 3;
                int row = i / 3;
                int bx = startX + col * (colWidth + 5);
                int by = top + 36 + row * 38;

                addDrawableChild(ButtonWidget.builder(
                        Text.literal(c.name + " [" + c.price + "]"),
                        b -> {
                            selectedCase = c;
                            page = 1;
                            rebuildWidgets();
                        }
                ).dimensions(bx, by, colWidth, 32).build());
            }

            addDrawableChild(ButtonWidget.builder(Text.literal("Продать руды (+CAS)"), b -> {
                runCommand("caser sellall");
            }).dimensions(cx - 205, top + 195, 130, 22).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("Моя статистика"), b -> {
                page = 3;
                rebuildWidgets();
            }).dimensions(cx - 65, top + 195, 130, 22).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> close())
                    .dimensions(cx + 75, top + 195, 130, 22).build());

        } else if (page == 1) {
            int balance = getLocalBalance();
            boolean canAfford = balance >= selectedCase.price;

            ButtonWidget openBtn = ButtonWidget.builder(
                    Text.literal(canAfford
                            ? "ОТКРЫТЬ КЕЙС ЗА " + selectedCase.price + " CAS"
                            : "НЕДОСТАТОЧНО CAS (" + selectedCase.price + ")"),
                    b -> startRoulette()
            ).dimensions(cx - 120, top + 165, 240, 26).build();
            openBtn.active = canAfford;
            addDrawableChild(openBtn);

            addDrawableChild(ButtonWidget.builder(Text.literal("← Назад к кейсам"), b -> {
                page = 0;
                rebuildWidgets();
            }).dimensions(cx - 80, top + 196, 160, 22).build());

        } else if (page == 2) {
            if (spinFinished && wonDrop != null) {
                addDrawableChild(ButtonWidget.builder(
                        Text.literal("Забрать в инвентарь"),
                        b -> {
                            runCommand("caser claim " + selectedCase.id + " " + wonDropIndex);
                            page = 1;
                            rebuildWidgets();
                        }
                ).dimensions(cx - 165, top + 165, 155, 26).build());

                addDrawableChild(ButtonWidget.builder(
                        Text.literal("Продать за +" + wonDrop.sellPrice + " CAS"),
                        b -> {
                            runCommand("caser quicksell " + wonDrop.sellPrice);
                            page = 1;
                            rebuildWidgets();
                        }
                ).dimensions(cx + 10, top + 165, 155, 26).build());

                addDrawableChild(ButtonWidget.builder(Text.literal("Открыть ещё раз"), b -> {
                    if (getLocalBalance() >= selectedCase.price) {
                        startRoulette();
                    } else {
                        page = 1;
                        rebuildWidgets();
                    }
                }).dimensions(cx - 80, top + 196, 160, 22).build());
            }

        } else if (page == 3) {
            addDrawableChild(ButtonWidget.builder(Text.literal("← Назад в меню"), b -> {
                page = 0;
                rebuildWidgets();
            }).dimensions(cx - 80, top + 185, 160, 24).build());
        }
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

        int cx = this.width / 2;
        int top = Math.max(20, (this.height - 230) / 2);

        context.fill(cx - 220, top - 8, cx + 220, top + 228, 0xCC12141D);
        context.drawBorder(cx - 220, top - 8, 440, 236, 0xFFFFAA00);

        context.drawTextWithShadow(this.textRenderer, Text.literal("§6§lCASER §f| Симулятор кейсов"), cx - 208, top + 4, 0xFFFFFF);
        String balText = "§eБаланс: §a" + getLocalBalance() + " CAS";
        context.drawTextWithShadow(this.textRenderer, Text.literal(balText), cx + 208 - this.textRenderer.getWidth(balText), top + 4, 0xFFFFFF);

        if (page == 0) {
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§7Выберите один из 12 кейсов:"), cx, top + 20, 0xCCCCCC);
            int colWidth = 135;
            int startX = cx - (colWidth * 3 + 10) / 2;
            for (int i = 0; i < CaserCases.ALL_CASES.size(); i++) {
                CaserCases.CaseDef c = CaserCases.ALL_CASES.get(i);
                int col = i % 3;
                int row = i / 3;
                int bx = startX + col * (colWidth + 5);
                int by = top + 36 + row * 38;
                context.drawItem(c.icon.getDefaultStack(), bx + 4, by + 8);
            }

        } else if (page == 1) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.literal("§6§l" + selectedCase.name + " §7— Содержимое кейса:"), cx, top + 24, 0xFFFFFF);

            int itemBoxWidth = 66;
            int totalW = selectedCase.drops.size() * (itemBoxWidth + 4);
            int startX = cx - totalW / 2;

            for (int i = 0; i < selectedCase.drops.size(); i++) {
                CaserCases.DropEntry d = selectedCase.drops.get(i);
                int bx = startX + i * (itemBoxWidth + 4);
                int by = top + 48;

                context.fill(bx, by, bx + itemBoxWidth, by + 95, 0xAA1E2230);
                context.drawBorder(bx, by, itemBoxWidth, 95, d.rarity.color);
                context.fill(bx, by + 90, bx + itemBoxWidth, by + 95, d.rarity.color);

                context.drawItem(d.createStack(), bx + 25, by + 18);
                context.drawCenteredTextWithShadow(this.textRenderer,
                        Text.literal(shorten(d.name, 10)), bx + itemBoxWidth / 2, by + 48, 0xFFFFFF);
                context.drawCenteredTextWithShadow(this.textRenderer,
                        Text.literal("§a" + d.sellPrice + " CAS"), bx + itemBoxWidth / 2, by + 68, 0x55FF55);
            }

        } else if (page == 2) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.literal("§6§lОткрытие: " + selectedCase.name), cx, top + 24, 0xFFFFFF);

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

            int boxLeft = cx - 195;
            int boxRight = cx + 195;
            int boxTop = top + 45;
            int boxBottom = top + 125;

            context.enableScissor(boxLeft, boxTop, boxRight, boxBottom);
            context.fill(boxLeft, boxTop, boxRight, boxBottom, 0xEE0B0D13);

            int slotWidth = 64;
            for (int i = 0; i < rouletteStrip.size(); i++) {
                CaserCases.DropEntry d = rouletteStrip.get(i);
                int sx = (int) (cx - 30 + i * slotWidth - scrollOffset);
                if (sx + 60 < boxLeft || sx > boxRight) continue;

                context.fill(sx, boxTop + 5, sx + 60, boxBottom - 5, 0xCC1C202E);
                context.drawBorder(sx, boxTop + 5, 60, 70, d.rarity.color);
                context.fill(sx, boxBottom - 10, sx + 60, boxBottom - 5, d.rarity.color);

                context.drawItem(d.createStack(), sx + 22, boxTop + 18);
                context.drawCenteredTextWithShadow(this.textRenderer,
                        Text.literal(shorten(d.name, 9)), sx + 30, boxTop + 48, 0xFFFFFF);
            }

            context.fill(cx - 1, boxTop, cx + 1, boxBottom, 0xFFFF3333);
            context.disableScissor();
            context.drawBorder(boxLeft, boxTop, 390, 80, 0xFFFFAA00);

            if (spinFinished && wonDrop != null) {
                context.drawCenteredTextWithShadow(this.textRenderer,
                        Text.literal("§aВыпало: §f§l" + wonDrop.name + " §7(" + wonDrop.rarity.title + ")"),
                        cx, top + 138, 0xFFFFFF);
            }

        } else if (page == 3) {
            CaserMod.PlayerData data = getLocalData();
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§6§lВаша статистика CASER"), cx, top + 30, 0xFFFFFF);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§fТекущий баланс: §e" + data.balance + " CAS"), cx, top + 65, 0xFFFFFF);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§fОткрыто кейсов: §b" + data.casesOpened), cx, top + 85, 0xFFFFFF);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§fВсего потрачено: §c" + data.totalSpent + " CAS"), cx, top + 105, 0xFFFFFF);
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("§fПоследний дроп: §d" + data.bestDrop), cx, top + 125, 0xFFFFFF);
        }

        super.render(context, mouseX, mouseY, delta);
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

    private String shorten(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + ".";
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
