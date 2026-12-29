package top.xukash.xukashbot;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

public class BotScreen extends Screen {
    private static final int PANEL_WIDTH = 316;
    private static final int PANEL_HEIGHT = 232;

    public BotScreen() { super(Text.literal("XUKASH BOT")); }

    private int panelX() { return (this.width - PANEL_WIDTH) / 2; }
    private int panelY() { return Math.max(8, (this.height - PANEL_HEIGHT) / 2); }

    @Override
    protected void init() {
        int x = panelX() + 16;
        int top = panelY() + 52;
        int w = PANEL_WIDTH - 32;
        int h = 30;

        // 1. Автоматическая ходьба
        addDrawableChild(ButtonWidget.builder(
            Text.literal(XukashBotClient.enabled() ? "■  ОСТАНОВИТЬ ХОДЬБУ" : "▶  АВТОМАТИЧЕСКАЯ ХОДЬБА"),
            button -> { XukashBotClient.toggleEnabled(); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top, w, h).build());

        // 2. Помощник в добыче ресурсов
        addDrawableChild(ButtonWidget.builder(
            Text.literal(XukashBotClient.minerEnabled() ? "■  ОСТАНОВИТЬ ДОБЫЧУ" : "◆  ВСПОМОГАТЕЛЬ В ДОБЫЧЕ РЕСУРСОВ"),
            button -> { XukashBotClient.toggleMiner(); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top + 39, w, h).build());

        // 3. Помощник в PvP
        addDrawableChild(ButtonWidget.builder(
            Text.literal("⚔  ВСПОМОГАТЕЛЬ В PvP" + (XukashBotClient.pvpEnabled() ? "  • АКТИВЕН" : "")),
            button -> {
                if (XukashBotClient.pvpEnabled()) XukashBotClient.togglePvp();
                else XukashBotClient.startPvpMode(1);
                if (client != null) client.setScreen(new BotScreen());
            }
        ).dimensions(x, top + 78, w, h).build());

        // 4. Помощник в фермерстве
        addDrawableChild(ButtonWidget.builder(
            Text.literal(XukashBotClient.farmerEnabled() ? "■  ОСТАНОВИТЬ ФЕРМЕРА" : "✦  ВСПОМОГАТЕЛЬ В ФЕРМЕРЕ"),
            button -> { XukashBotClient.toggleFarmer(); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top + 117, w, h).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);

        int px = panelX();
        int py = panelY();

        // Futuristic graphite panel with electric violet/cyan accents.
        context.fill(px - 2, py - 2, px + PANEL_WIDTH + 2, py + PANEL_HEIGHT + 2, 0xFF090B14);
        context.fill(px, py, px + PANEL_WIDTH, py + PANEL_HEIGHT, 0xFF151927);
        context.fill(px, py, px + PANEL_WIDTH, py + 3, 0xFF9B5CFF);
        context.fill(px, py + 3, px + 4, py + PANEL_HEIGHT, 0xFF38D9FF);
        context.fill(px + PANEL_WIDTH - 4, py + 3, px + PANEL_WIDTH, py + PANEL_HEIGHT, 0xFF9B5CFF);
        context.fill(px + 12, py + 42, px + PANEL_WIDTH - 12, py + 43, 0xFF343B55);

        context.drawCenteredTextWithShadow(textRenderer, Text.literal("XUKASH  /  BOT CONTROL"),
            width / 2, py + 13, 0xFFF4FAFF);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("AUTOMATION  •  MODULES"),
            width / 2, py + 29, 0xFF8C9BBF);

        context.drawCenteredTextWithShadow(textRenderer, Text.literal("ЧЕТЫРЕ МОДУЛЯ  •  ВЫБЕРИ РЕЖИМ"),
            width / 2, py + 190, 0xFF9CA8C8);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("XK  //  1.21.4"),
            width / 2, py + 211, 0xFF596783);

        super.render(context, mouseX, mouseY, delta);
    }
}
