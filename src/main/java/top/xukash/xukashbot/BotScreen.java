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
        int top = Math.max(8, (this.height - 180) / 2);

        addDrawableChild(ButtonWidget.builder(
            Text.literal(XukashBotClient.enabled() ? "Остановить ходьбу" : "Запустить ходьбу"),
            button -> { XukashBotClient.toggleEnabled(); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top, w, 20).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal(XukashBotClient.minerEnabled() ? "Остановить шахтёра" : "Запустить шахтёра"),
            button -> { XukashBotClient.toggleMiner(); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top + 30, w, 20).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal(XukashBotClient.farmerEnabled() ? "Остановить фермера" : "Запустить фермера"),
            button -> { XukashBotClient.toggleFarmer(); if (client != null) client.setScreen(new BotScreen()); }
        ).dimensions(x, top + 90, w, 20).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal("Вспомогатель в PvP" + (XukashBotClient.pvpEnabled() ? " ✓" : "")),
            button -> {
                if (XukashBotClient.pvpEnabled()) XukashBotClient.togglePvp();
                else XukashBotClient.startPvpMode(1);
                if (client != null) client.setScreen(new BotScreen());
            }
        ).dimensions(x, top + 60, w, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        int top = Math.max(8, (this.height - 180) / 2);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("XUKASH BOT"),
            width / 2, Math.max(2, top - 14), 0xFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Ты сам наводишься и двигаешься"),
            width / 2, top + 124, 0xAFC8FF);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Бот помогает наносить удары"),
            width / 2, top + 142, 0xAFC8FF);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Нажми кнопку ещё раз, чтобы остановить"),
            width / 2, top + 160, 0xAFC8FF);
        super.render(context, mouseX, mouseY, delta);
    }
}
