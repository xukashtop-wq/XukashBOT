package top.xukash.xukashbot;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class BotScreen extends Screen {
    public BotScreen() { super(Text.literal("XUKASH BOT")); }

    @Override
    protected void init() {
        int panelWidth = 250;
        int x = width / 2 - panelWidth / 2;
        int y = height / 2;
        addDrawableChild(ButtonWidget.builder(
            Text.literal(XukashBotClient.enabled() ? "ОСТАНОВИТЬ" : "ЗАПУСТИТЬ"),
            b -> { XukashBotClient.toggleEnabled(); b.setMessage(Text.literal(XukashBotClient.enabled() ? "ОСТАНОВИТЬ" : "ЗАПУСТИТЬ")); }
        ).dimensions(x + 25, y - 2, 200, 22).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("ЗАКРЫТЬ"), b -> close())
            .dimensions(x + 25, y + 28, 200, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        int x = width / 2 - 140;
        int y = height / 2 - 100;
        context.fill(x, y, x + 280, y + 190, 0xEE101827);
        context.fill(x, y, x + 280, y + 3, 0xFF35C9D0);
        context.drawCenteredTextWithShadow(textRenderer, "XUKASH BOT", width / 2, y + 16, 0xFF65E6E0);
        context.drawCenteredTextWithShadow(textRenderer, "АВТОНОМНОЕ ПЕРЕДВИЖЕНИЕ", width / 2, y + 34, 0xFFB7C7D8);
        context.fill(x + 20, y + 55, x + 260, y + 56, 0xFF34465A);
        String status = XukashBotClient.enabled() ? "СТАТУС: РАБОТАЕТ" : "СТАТУС: ОСТАНОВЛЕН";
        int statusColor = XukashBotClient.enabled() ? 0xFF63E6A3 : 0xFFFF9B8F;
        context.drawCenteredTextWithShadow(textRenderer, status, width / 2, y + 66, statusColor);
        context.drawCenteredTextWithShadow(textRenderer, "• Самостоятельно поворачивается", width / 2, y + 91, 0xFFE2EAF2);
        context.drawCenteredTextWithShadow(textRenderer, "• Прыгает и обходит препятствия", width / 2, y + 106, 0xFFE2EAF2);
        context.drawCenteredTextWithShadow(textRenderer, "• Пытается не сходить с края", width / 2, y + 121, 0xFFE2EAF2);
        context.drawCenteredTextWithShadow(textRenderer, "Открыть меню: Right Shift", width / 2, y + 166, 0xFF91A4B8);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(null);
    }
}
