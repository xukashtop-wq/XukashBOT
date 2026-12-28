package top.xukash.xukashbot;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class BotScreen extends Screen {
    private static final int PANEL_WIDTH = 356;
    private static final int PANEL_HEIGHT = 348;

    public BotScreen() {
        super(Text.literal("XUKASH BOT"));
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(PANEL_WIDTH, width - 20);
        int y = (height - PANEL_HEIGHT) / 2;
        int buttonWidth = Math.min(276, panelWidth - 44);
        int buttonX = (width - buttonWidth) / 2;

        addDrawableChild(ButtonWidget.builder(
            Text.literal(XukashBotClient.enabled() ? "■  ОСТАНОВИТЬ БОТА" : "▶  ЗАПУСТИТЬ БОТА"),
            b -> {
                XukashBotClient.toggleEnabled();
                b.setMessage(Text.literal(XukashBotClient.enabled() ? "■  ОСТАНОВИТЬ БОТА" : "▶  ЗАПУСТИТЬ БОТА"));
            }
        ).dimensions(buttonX, y + 245, buttonWidth, 23).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal("ТРОПИНКИ  ·  " + (XukashBotClient.trailFollowing() ? "ВКЛ" : "ВЫКЛ")),
            b -> {
                XukashBotClient.toggleTrailFollowing();
                b.setMessage(Text.literal("ТРОПИНКИ  ·  " + (XukashBotClient.trailFollowing() ? "ВКЛ" : "ВЫКЛ")));
            }
        ).dimensions(buttonX, y + 272, buttonWidth, 20).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal("СПРИНТ  ·  " + (XukashBotClient.sprintEnabled() ? "ВКЛ" : "ВЫКЛ")),
            b -> {
                XukashBotClient.toggleSprint();
                b.setMessage(Text.literal("СПРИНТ  ·  " + (XukashBotClient.sprintEnabled() ? "ВКЛ" : "ВЫКЛ")));
            }
        ).dimensions(buttonX, y + 295, buttonWidth, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("ЗАКРЫТЬ МЕНЮ"), b -> close())
            .dimensions(buttonX, y + 320, buttonWidth, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);

        int panelWidth = Math.min(PANEL_WIDTH, width - 20);
        int x = (width - panelWidth) / 2;
        int y = (height - PANEL_HEIGHT) / 2;
        int right = x + panelWidth;

        // Bright red + warm-white visual identity with a dark premium accent.
        context.fill(x - 2, y - 2, right + 2, y + PANEL_HEIGHT + 2, 0xFFFF334B);
        context.fill(x, y, right, y + PANEL_HEIGHT, 0xFFF8F5F5);
        context.fill(x, y, right, y + 66, 0xFFB91F36);
        context.fill(x, y + 63, right, y + 66, 0xFFFF5265);

        context.drawText(textRenderer, "XUKASH", x + 22, y + 17, 0xFFFFFFFF, true);
        context.drawText(textRenderer, "BOT  /  CONTROL CENTER", x + 22, y + 34, 0xFFFFDDE1, false);
        context.fill(right - 66, y + 18, right - 22, y + 48, 0x55FFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, "XB", right - 44, y + 28, 0xFFFFFFFF);

        context.drawText(textRenderer, "АВТОНОМНОЕ УПРАВЛЕНИЕ", x + 22, y + 82, 0xFF8F172B, true);

        boolean active = XukashBotClient.enabled() || XukashBotClient.minerEnabled();
        int pillColor = active ? 0xFFD8F5E5 : 0xFFFFE1E3;
        int statusColor = active ? 0xFF176B43 : 0xFF9E2637;
        context.fill(x + 22, y + 103, right - 22, y + 130, pillColor);
        context.drawCenteredTextWithShadow(textRenderer,
            XukashBotClient.minerEnabled() ? "●  ШАХТЁР РАБОТАЕТ" : active ? "●  СИСТЕМА АКТИВНА" : "●  СИСТЕМА ОСТАНОВЛЕНА",
            width / 2, y + 112, statusColor);

        context.drawText(textRenderer, "ВОЗМОЖНОСТИ", x + 22, y + 147, 0xFFB91F36, true);
        context.drawText(textRenderer, "Плавные повороты прямо во время движения", x + 28, y + 166, 0xFF34313A, false);
        context.drawText(textRenderer, "Обход препятствий и поиск прохода", x + 28, y + 182, 0xFF34313A, false);
        context.drawText(textRenderer, "Движение по непрерывным дорожкам", x + 28, y + 198, 0xFF34313A, false);

        context.fill(x + 22, y + 210, right - 22, y + 211, 0xFFE7C8CD);
        context.drawCenteredTextWithShadow(textRenderer, "ЧАТ-ПРИВЕТСТВИЕ  ·  КЛАВИША I", width / 2, y + 333, 0xFF9E2637);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(null);
    }
}
