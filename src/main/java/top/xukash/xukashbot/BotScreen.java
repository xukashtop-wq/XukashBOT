package top.xukash.xukashbot;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.text.Text;

public class BotScreen extends Screen {
    private static final int PANEL_WIDTH = 440;
    private static final int PANEL_HEIGHT = 380;

    public BotScreen() {
        super(Text.literal("XUKASH BOT"));
    }

    @Override
    protected void init() {
        clearChildren();

        int panelWidth = Math.min(PANEL_WIDTH, Math.max(220, width - 32));
        int x = (width - panelWidth) / 2;
        int buttonWidth = panelWidth - 40;
        int y = (height - PANEL_HEIGHT) / 2 + 146;

        addDrawableChild(new AccentButton(x, y, buttonWidth, 30,
            XukashBotClient.enabled() ? "■  ОСТАНОВИТЬ БОТА" : "▶  ЗАПУСТИТЬ БОТА",
            () -> {
                XukashBotClient.toggleEnabled();
                refreshButtons();
            }, true));

        addDrawableChild(new AccentButton(x, y + 38, buttonWidth, 30,
            minerLabel(), () -> {
                XukashBotClient.toggleMiner();
                refreshButtons();
            }, true));

        addDrawableChild(new AccentButton(x, y + 76, buttonWidth, 30,
            "ТРОПИНКИ  ·  " + (XukashBotClient.trailFollowing() ? "ВКЛ" : "ВЫКЛ"),
            () -> {
                XukashBotClient.toggleTrailFollowing();
                refreshButtons();
            }, false));

        addDrawableChild(new AccentButton(x, y + 114, buttonWidth, 30,
            "СПРИНТ  ·  " + (XukashBotClient.sprintEnabled() ? "ВКЛ" : "ВЫКЛ"),
            () -> {
                XukashBotClient.toggleSprint();
                refreshButtons();
            }, false));

        addDrawableChild(new AccentButton(x, y + 152, buttonWidth, 30,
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

        // Clean graphite panel with restrained teal accents and aligned controls.
        context.fill(x - 2, y - 2, right + 2, y + PANEL_HEIGHT + 2, 0xFF34404D);
        context.fill(x, y, right, y + PANEL_HEIGHT, 0xFF202832);
        context.fill(x, y, right, y + 62, 0xFF151B23);
        context.fill(x, y + 60, right, y + 63, 0xFF55B8B0);

        context.drawText(textRenderer, "XUKASH BOT", x + 22, y + 16, 0xFFF0F4F7, true);
        context.drawText(textRenderer, "ПАНЕЛЬ УПРАВЛЕНИЯ", x + 22, y + 36, 0xFF9BAAB8, false);
        context.fill(right - 64, y + 15, right - 22, y + 46, 0xFF293541);
        context.drawCenteredTextWithShadow(textRenderer, "XB", right - 43, y + 26, 0xFF78D3CB);

        boolean active = XukashBotClient.enabled() || XukashBotClient.minerEnabled();
        int pillColor = active ? 0xFF234A49 : 0xFF303A46;
        int statusColor = active ? 0xFF8BE0D6 : 0xFFB7C0C9;
        context.fill(x + 22, y + 78, right - 22, y + 106, pillColor);
        String status = XukashBotClient.minerEnabled() ? "●  ШАХТЁР АКТИВЕН"
            : XukashBotClient.enabled() ? "●  БОТ АКТИВЕН" : "●  ОСТАНОВЛЕН";
        context.drawCenteredTextWithShadow(textRenderer, status, width / 2, y + 88, statusColor);

        context.drawText(textRenderer, "РЕЖИМЫ И УПРАВЛЕНИЕ", x + 22, y + 120, 0xFF8BE0D6, true);
        context.fill(x + 22, y + 340, right - 22, y + 341, 0xFF3B4855);
        context.drawText(textRenderer, "ШАХТЁР: " + XukashBotClient.minerStatus(),
            x + 22, y + 350, 0xFFB7DCD8, false);
        context.drawCenteredTextWithShadow(textRenderer, "ЧАТ-ПРИВЕТСТВИЕ  ·  КЛАВИША I",
            width / 2, y + 364, 0xFF9BAAB8);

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
                ? (hovered ? 0xFF356D70 : 0xFF2A454B)
                : (hovered ? 0xFF354454 : 0xFF28333F);
            int border = primary ? 0xFF6CBEB7 : 0xFF465563;
            int text = 0xFFE7EDF2;

            context.fill(getX(), getY(), getX() + width, getY() + height, border);
            context.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, fill);
            context.drawCenteredTextWithShadow(BotScreen.this.textRenderer, getMessage(),
                getX() + width / 2, getY() + (height - 8) / 2, text);
        }
    }
}
