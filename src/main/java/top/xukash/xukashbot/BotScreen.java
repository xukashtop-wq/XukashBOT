package top.xukash.xukashbot;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

public class BotScreen extends Screen {
    public BotScreen() { super(Text.literal("XUKASH BOT")); }

    @Override
    protected void init() {
        int w = 250;
        int x = (this.width - w) / 2;
        int top = Math.max(8, (this.height - 224) / 2);

        addDrawableChild(ButtonWidget.builder(
            Text.literal(XukashBotClient.enabled() ? "Остановить ходьбу" : "Запустить ходьбу"),
            button -> { XukashBotClient.toggleEnabled(); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top, w, 20).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal(XukashBotClient.minerEnabled() ? "Остановить шахтёра" : "Запустить шахтёра"),
            button -> { XukashBotClient.toggleMiner(); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top + 26, w, 20).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal("Начать PvP: КРИТЫ" + (XukashBotClient.pvpEnabled() && XukashBotClient.pvpMode() == 0 ? " ✓" : "")),
            button -> { XukashBotClient.startPvpMode(0); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top + 58, w, 20).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal("Начать PvP: КОМБО" + (XukashBotClient.pvpEnabled() && XukashBotClient.pvpMode() == 1 ? " ✓" : "")),
            button -> { XukashBotClient.startPvpMode(1); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top + 102, w, 20).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal("Начать PvP: КРИТ-КОМБО" + (XukashBotClient.pvpEnabled() && XukashBotClient.pvpMode() == 2 ? " ✓" : "")),
            button -> { XukashBotClient.startPvpMode(2); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top + 146, w, 20).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal("Остановить PvP"),
            button -> { XukashBotClient.togglePvp(); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top + 190, w, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        int top = Math.max(8, (this.height - 224) / 2);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("XUKASH BOT"),
            width / 2, Math.max(2, top - 14), 0xFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Ты сам наводишься и двигаешься"),
            width / 2, top + 81, 0xAFC8FF);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Бот только наносит удары"),
            width / 2, top + 125, 0xAFC8FF);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Криты — только при твоём падении"),
            width / 2, top + 169, 0xAFC8FF);
        super.render(context, mouseX, mouseY, delta);
    }
}
