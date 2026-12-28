package top.xukash.xukashbot;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class BotScreen extends Screen {
    private static final int PANEL_WIDTH = 340;
    private static final int PANEL_HEIGHT = 292;

    public BotScreen() {
        super(Text.literal("XUKASH BOT"));
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(PANEL_WIDTH, width - 20);
        int x = (width - panelWidth) / 2;
        int y = (height - PANEL_HEIGHT) / 2;
        int buttonWidth = Math.min(250, panelWidth - 40);
        int buttonX = width / 2 - buttonWidth / 2;

        addDrawableChild(ButtonWidget.builder(
            Text.literal(XukashBotClient.enabled() ? "ОСТАНОВИТЬ" : "ЗАПУСТИТЬ"),
            b -> {
                XukashBotClient.toggleEnabled();
                b.setMessage(Text.literal(XukashBotClient.enabled() ? "ОСТАНОВИТЬ" : "ЗАПУСТИТЬ"));
            }
        ).dimensions(buttonX, y + 170, buttonWidth, 22).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal("Тропинки: " + (XukashBotClient.trailFollowing() ? "ВКЛ" : "ВЫКЛ")),
            b -> {
                XukashBotClient.toggleTrailFollowing();
                b.setMessage(Text.literal("Тропинки: " + (XukashBotClient.trailFollowing() ? "ВКЛ" : "ВЫКЛ")));
            }
        ).dimensions(buttonX, y + 199, buttonWidth, 20).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal("Спринт: " + (XukashBotClient.sprintEnabled() ? "ВКЛ" : "ВЫКЛ")),
            b -> {
                XukashBotClient.toggleSprint();
                b.setMessage(Text.literal("Спринт: " + (XukashBotClient.sprintEnabled() ? "ВКЛ" : "ВЫКЛ")));
            }
        ).dimensions(buttonX, y + 224, buttonWidth, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("ЗАКРЫТЬ"), b -> close())
            .dimensions(buttonX, y + 249, buttonWidth, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);

        int panelWidth = Math.min(PANEL_WIDTH, width - 20);
        int x = (width - panelWidth) / 2;
        int y = (height - PANEL_HEIGHT) / 2;

        context.fill(x, y, x + panelWidth, y + PANEL_HEIGHT, 0xEE101827);
        context.fill(x, y, x + panelWidth, y + 3, 0xFF35C9D0);
        context.drawCenteredTextWithShadow(textRenderer, "XUKASH BOT", width / 2, y + 16, 0xFF65E6E0);
        context.drawCenteredTextWithShadow(textRenderer, "АВТОНОМНОЕ ПЕРЕДВИЖЕНИЕ", width / 2, y + 35, 0xFFB7C7D8);
        context.fill(x + 20, y + 58, x + panelWidth - 20, y + 59, 0xFF34465A);

        String status = XukashBotClient.enabled() ? "СТАТУС: РАБОТАЕТ" : "СТАТУС: ОСТАНОВЛЕН";
        int statusColor = XukashBotClient.enabled() ? 0xFF63E6A3 : 0xFFFF9B8F;
        context.drawCenteredTextWithShadow(textRenderer, status, width / 2, y + 72, statusColor);

        context.drawCenteredTextWithShadow(textRenderer, "• Плавно меняет направление", width / 2, y + 96, 0xFFE2EAF2);
        context.drawCenteredTextWithShadow(textRenderer, "• Обходит встречающиеся препятствия", width / 2, y + 113, 0xFFE2EAF2);
        context.drawCenteredTextWithShadow(textRenderer, "• Снег проходит без прыжков", width / 2, y + 130, 0xFFE2EAF2);
        context.drawCenteredTextWithShadow(textRenderer, "• Держится непрерывной дорожки", width / 2, y + 147, 0xFFE2EAF2);
        context.drawCenteredTextWithShadow(textRenderer, "Спринт включён во время движения", width / 2, y + 165, 0xFF65E6E0);
        context.drawCenteredTextWithShadow(textRenderer, "Чат-приветствие: клавиша I", width / 2, y + 181, 0xFF65E6E0);

        context.drawCenteredTextWithShadow(textRenderer, "Открыть меню: Right Shift", width / 2, y + 276, 0xFF91A4B8);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(null);
    }
}