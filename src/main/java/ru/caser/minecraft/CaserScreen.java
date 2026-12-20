package ru.caser.minecraft;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class CaserScreen extends Screen {
    private int page = 0;
    public CaserScreen() { super(Text.literal("CASER")); }
    @Override protected void init() { build(); }

    private void build() {
        clearChildren();
        int cx = width / 2, top = height / 2 - 82;
        addButton("Главная", b -> { page = 0; build(); }, cx - 205, top - 39, 95);
        addButton("Награды", b -> { page = 1; build(); }, cx - 105, top - 39, 95);
        addButton("Испытания", b -> { page = 2; build(); }, cx - 5, top - 39, 95);
        addButton("Продать всё", b -> run("caser sellall"), cx + 95, top - 39, 105);
        if (page == 0) {
            addButton("Открыть магазин наград", b -> { page = 1; build(); }, cx - 105, top + 67, 210, 24);
            addButton("Моя статистика", b -> run("caser stats"), cx - 105, top + 98, 210, 20);
        } else if (page == 1) {
            addButton("3 алмаза — 250 CAS", b -> run("caser claim diamond"), cx - 190, top + 15, 180);
            addButton("Золотое яблоко — 700 CAS", b -> run("caser claim apple"), cx + 10, top + 15, 180);
            addButton("4 незеритовых слитка — 1800 CAS", b -> run("caser claim netherite"), cx - 190, top + 48, 180);
            addButton("Элитры — 6000 CAS", b -> run("caser claim elytra"), cx + 10, top + 48, 180);
            addButton("Яйцо дракона — 12000 CAS", b -> run("caser claim dragon_egg"), cx - 90, top + 81, 180);
        } else {
            addButton("Лёгкое: 50 CAS / уровень 5", b -> run("caser trial easy"), cx - 190, top + 15, 180);
            addButton("Обычное: 150 CAS / уровень 15", b -> run("caser trial normal"), cx - 190, top + 48, 180);
            addButton("Сложное: 300 CAS / уровень 30", b -> run("caser trial hard"), cx - 190, top + 81, 180);
            addButton("Моя статистика", b -> run("caser stats"), cx - 90, top + 114, 180);
        }
    }
    private void addButton(String label, net.minecraft.client.gui.widget.ButtonWidget.PressAction action, int x, int y, int w) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), action).dimensions(x, y, w, 24).build());
    }
    private void run(String command) {
        if (client != null && client.player != null) client.player.networkHandler.sendChatCommand(command);
    }
    @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        renderBackground(ctx, mouseX, mouseY, delta);
        int cx = width / 2, top = height / 2 - 82;
        ctx.fill(0, 0, width, height, 0xB0080612);
        ctx.fill(cx - 220, top - 57, cx + 220, top + 153, 0xFF171323);
        ctx.fill(cx - 220, top - 57, cx + 220, top - 54, 0xFFB45CFF);
        ctx.fill(cx - 220, top + 150, cx + 220, top + 153, 0xFF6F36A8);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("CASER"), cx, top - 48, 0xFFE9D4FF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("MINECRAFT EDITION"), cx, top - 29, 0xFFAA9BBF);
        if (page == 0) {
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("ТВОЯ КОЛЛЕКЦИЯ НАЧИНАЕТСЯ ЗДЕСЬ"), cx, top + 19, 0xFFFFFFFF);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Продавай ресурсы и забирай гарантированные награды."), cx, top + 42, 0xFFBEB3CC);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Баланс: /caser balance  •  Статистика: /caser stats"), cx, top + 123, 0xFF8F7FA5);
        } else if (page == 1) {
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("МАГАЗИН НАГРАД"), cx, top - 2, 0xFFFFFFFF);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Цена и предмет известны до покупки."), cx, top + 119, 0xFFBEB3CC);
        } else {
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("ИСПЫТАНИЯ"), cx, top - 2, 0xFFFFFFFF);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Проверка зависит от уровня опыта, не от случайности."), cx, top + 119, 0xFFFFD18A);
        }
        super.render(ctx, mouseX, mouseY, delta);
    }
    @Override public boolean shouldPause() { return false; }
}
