package top.xukash.xukashbot;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

public class BotScreen extends Screen {
    public BotScreen() { super(Text.literal("XUKASH BOT")); }

    @Override
    protected void init() {
        int w = 230;
        int x = (this.width - w) / 2;
        int top = Math.max(12, (this.height - 174) / 2);
        addDrawableChild(ButtonWidget.builder(
            Text.literal(XukashBotClient.enabled() ? "Остановить ходьбу" : "Запустить ходьбу"),
            button -> { XukashBotClient.toggleEnabled(); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top, w, 20).build());
        addDrawableChild(ButtonWidget.builder(
            Text.literal(XukashBotClient.minerEnabled() ? "Остановить шахтёра" : "Запустить шахтёра"),
            button -> { XukashBotClient.toggleMiner(); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top + 26, w, 20).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal("PvP — КРИТЫ" + (XukashBotClient.pvpEnabled() && XukashBotClient.pvpMode() == 0 ? " ✓" : "")),
            button -> { XukashBotClient.startPvpMode(0); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top + 58, w, 20).build());
        addDrawableChild(ButtonWidget.builder(
            Text.literal("PvP — КОМБО" + (XukashBotClient.pvpEnabled() && XukashBotClient.pvpMode() == 1 ? " ✓" : "")),
            button -> { XukashBotClient.startPvpMode(1); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top + 84, w, 20).build());
        addDrawableChild(ButtonWidget.builder(
            Text.literal("PvP — КРИТ-КОМБО" + (XukashBotClient.pvpEnabled() && XukashBotClient.pvpMode() == 2 ? " ✓" : "")),
            button -> { XukashBotClient.startPvpMode(2); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top + 110, w, 20).build());
        addDrawableChild(ButtonWidget.builder(
            Text.literal("Остановить PvP"),
            button -> { XukashBotClient.togglePvp(); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top + 142, w, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("XUKASH BOT"),
            width / 2, Math.max(2, (height - 174) / 2 - 14), 0xFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }
}
