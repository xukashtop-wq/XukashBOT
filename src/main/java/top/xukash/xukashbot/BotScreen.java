package top.xukash.xukashbot;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.text.Text;

public class BotScreen extends Screen {
    private static final int PANEL_WIDTH = 340;
    private static final int PANEL_HEIGHT = 350;

    public BotScreen() {
        super(Text.literal("XUKASH BOT"));
    }

    @Override
    protected void init() {
        clearChildren();

        int panelWidth = Math.min(PANEL_WIDTH, width - 20);
        int x = (width - panelWidth) / 2 + 20;
        int buttonWidth = panelWidth - 40;
        int y = (height - PANEL_HEIGHT) / 2 + 174;

        addDrawableChild(new AccentButton(x, y, buttonWidth, 24,
            XukashBotClient.enabled() ? "■  ОСТАНОВИТЬ БОТА" : "▶  ЗАПУСТИТЬ БОТА",
            () -> {
                XukashBotClient.toggleEnabled();
                refreshButtons();
            }, true));

        addDrawableChild(new AccentButton(x, y + 30, buttonWidth, 25,
            minerLabel(), () -> {
                XukashBotClient.toggleMiner();
                refreshButtons();
            }, true));

        addDrawableChild(new AccentButton(x, y + 60, buttonWidth, 25,
            "ТРОПИНКИ  ·  " + (XukashBotClient.trailFollowing() ? "ВКЛ" : "ВЫКЛ"),
            () -> {
                XukashBotClient.toggleTrailFollowing();
                refreshButtons();
            }, false));

        addDrawableChild(new AccentButton(x, y + 90, buttonWidth, 25,
            "СПРИНТ  ·  " + (XukashBotClient.sprintEnabled() ? "ВКЛ" : "ВЫКЛ"),
            () -> {
                XukashBotClient.toggleSprint();
                refreshButtons();
            }, false));

        addDrawableChild(new AccentButton(x, y + 120, buttonWidth, 25,
            "ЗАКРЫТЬ МЕНЮ", this::close, false));
    }

    private String minerLabel() {
        return XukashBotClient.minerEnabled() ? "■  ОСТАНОВИТЬ ШАХТЁРА" : "⛏  ЗАПУСТИТЬ ШАХТЁРА";
    }

    private void refreshButtons() {
        if (client != null) client.setScreen(new BotScreen());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);

        int panelWidth = Math.min(PANEL_WIDTH, width - 20);
        int x = (width - panelWidth) / 2;
        int y = (height - PANEL_HEIGHT) / 2;
        int right = x + panelWidth;

        // Dark graphite + electric cyan + amber mining-control theme.
        context.fill(x - 2, y - 2, right + 2, y + PANEL_HEIGHT + 2, 0xFF18D7D0);
        context.fill(x, y, right, y + PANEL_HEIGHT, 0xFF171D29);
        context.fill(x, y, right, y + 70, 0xFF202C3D);
        context.fill(x, y + 67, right, y + 70, 0xFF20D9D2);

        context.drawText(textRenderer, "XUKASH", x + 22, y + 17, 0xFFEAFBFF, true);
        context.drawText(textRenderer, "BOT  /  CONTROL CENTER", x + 22, y + 36, 0xFF9EF8F2, false);
        context.fill(right - 66, y + 18, right - 22, y + 50, 0x5538E8DF);
        context.drawCenteredTextWithShadow(textRenderer, "XB", right - 44, y + 29, 0xFFEAFBFF);

        context.drawText(textRenderer, "АВТОНОМНОЕ УПРАВЛЕНИЕ", x + 22, y + 88, 0xFF20CFC7, true);

        boolean active = XukashBotClient.enabled() || XukashBotClient.minerEnabled();
        int pillColor = active ? 0xFF153F43 : 0xFF273344;
        int statusColor = active ? 0xFF7AF0D8 : 0xFFFFC56B;
        context.fill(x + 22, y + 110, right - 22, y + 138, pillColor);
        String status = XukashBotClient.minerEnabled() ? "●  ШАХТЁР РАБОТАЕТ"
            : XukashBotClient.enabled() ? "●  БОТ РАБОТАЕТ" : "●  СИСТЕМА ОСТАНОВЛЕНА";
        context.drawCenteredTextWithShadow(textRenderer, status, width / 2, y + 120, statusColor);

        context.drawText(textRenderer, "ВОЗМОЖНОСТИ", x + 22, y + 155, 0xFF20CFC7, true);
        context.drawText(textRenderer, "Плавные повороты и спринт", x + 28, y + 175, 0xFFD6E2F0, false);
        context.drawText(textRenderer, "Обход препятствий и движение по тропинкам", x + 28, y + 191, 0xFFD6E2F0, false);
        context.drawText(textRenderer, "Поиск руды и добыча камня", x + 28, y + 207, 0xFFD6E2F0, false);

        context.fill(x + 22, y + 220, right - 22, y + 221, 0xFF34495D);
        context.drawText(textRenderer, "ШАХТЁР: " + XukashBotClient.minerStatus(), x + 22, y + 232, 0xFF76FFF4, false);
        context.drawCenteredTextWithShadow(textRenderer, "ЧАТ-ПРИВЕТСТВИЕ  ·  КЛАВИША I",
            width / 2, y + 336, 0xFFFFC56B);

        super.render(context, mouseX, mouseY, delta);
    }

    private final class AccentButton extends PressableWidget {
        private final Runnable action;
        private final boolean primary;

        AccentButton(int x, int y, int width, int height, String label, Runnable action, boolean primary) {
            super(x, y, width, height, Text.literal(label));
            this.action = action;
            this.primary = primary;
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            boolean hovered = isHovered();
            int fill = primary
                ? (hovered ? 0xFF20D9D2 : 0xFF176F79)
                : (hovered ? 0xFF2D4357 : 0xFF202C3D);
            int border = primary ? 0xFF76FFF4 : 0xFF20CFC7;
            int text = primary || hovered ? 0xFFEAFBFF : 0xFF9EF8F2;

            context.fill(getX(), getY(), getX() + width, getY() + height, border);
            context.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, fill);
            context.drawCenteredTextWithShadow(BotScreen.this.textRenderer, getMessage(),
                getX() + width / 2, getY() + (height - 8) / 2, text);
        }
    }
}
