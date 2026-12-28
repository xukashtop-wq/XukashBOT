package top.xukash.xukashbot;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class BotScreen extends Screen {
    public BotScreen() { super(Text.literal("XUKASH BOT")); }
    @Override protected void init() {
        int x = width / 2 - 100;
        addDrawableChild(ButtonWidget.builder(Text.literal(XukashBotClient.enabled() ? "BOT: ON" : "BOT: OFF"), b -> { XukashBotClient.toggleEnabled(); b.setMessage(Text.literal(XukashBotClient.enabled() ? "BOT: ON" : "BOT: OFF")); }).dimensions(x, height / 2 - 30, 200, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("MODE: " + (XukashBotClient.follow() ? "FOLLOW" : "WANDER")), b -> { XukashBotClient.toggleMode(); b.setMessage(Text.literal("MODE: " + (XukashBotClient.follow() ? "FOLLOW" : "WANDER"))); }).dimensions(x, height / 2, 200, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("CLOSE"), b -> close()).dimensions(x, height / 2 + 30, 200, 20).build());
    }
    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, "XUKASH BOT", width / 2, height / 2 - 75, 0x55FFFF);
        context.drawCenteredTextWithShadow(textRenderer, "Walking only • Right Shift", width / 2, height / 2 + 65, 0xAAAAAA);
        super.render(context, mouseX, mouseY, delta);
    }
    @Override public void close() { XukashBotClient.release(); if (client != null) client.setScreen(null); }
}
