package top.xukash.xukashbot;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.text.Text;

public class BotScreen extends Screen {
    private static final int PANEL_WIDTH = 460;
    private static final int PANEL_HEIGHT = 430;

    public BotScreen() {
        super(Text.literal("BOT FARM"));
    }

    private int panelX() {
        return (width - Math.min(PANEL_WIDTH, Math.max(240, width - 32))) / 2;
    }

    private int panelY() {
        return (height - PANEL_HEIGHT) / 2;
    }

    private int panelWidth() {
        return Math.min(PANEL_WIDTH, Math.max(240, width - 32));
    }

    @Override
    protected void init() {
        clearChildren();
        int x = panelX() + 20;
        int buttonWidth = panelWidth() - 40;
        int y = panelY() + 140;

        addDrawableChild(new CrateButton(x, y, buttonWidth, 34,
            XukashBotClient.enabled() ? "■  ОСТАНОВИТЬ БОТА" : "▶  ЗАПУСТИТЬ БОТА",
            () -> {
                XukashBotClient.toggleEnabled();
                refreshButtons();
            }, true));

        addDrawableChild(new CrateButton(x, y + 42, buttonWidth, 34,
            minerLabel(), () -> {
                XukashBotClient.toggleMiner();
                refreshButtons();
            }, true));

        addDrawableChild(new CrateButton(x, y + 84, buttonWidth, 34,
            "ТРОПИНКИ   ·   " + (XukashBotClient.trailFollowing() ? "ВКЛ" : "ВЫКЛ"),
            () -> {
                XukashBotClient.toggleTrailFollowing();
                refreshButtons();
            }, false));

        addDrawableChild(new CrateButton(x, y + 126, buttonWidth, 34,
            "СПРИНТ   ·   " + (XukashBotClient.sprintEnabled() ? "ВКЛ" : "ВЫКЛ"),
            () -> {
                XukashBotClient.toggleSprint();
                refreshButtons();
            }, false));

        addDrawableChild(new CrateButton(x, y + 168, buttonWidth, 34,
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

        int x = panelX();
        int y = panelY();
        int right = x + panelWidth();

        // Crate-inspired interface: graphite shell, layered module cards and warm loot-gold accents.
        context.fill(x - 3, y - 3, right + 3, y + PANEL_HEIGHT + 3, 0xFF090D13);
        context.fill(x - 1, y - 1, right + 1, y + PANEL_HEIGHT + 1, 0xFFB88B48);
        context.fill(x, y, right, y + PANEL_HEIGHT, 0xFF171E28);
        context.fill(x, y, right, y + 66, 0xFF10161F);
        context.fill(x, y + 64, right, y + 67, 0xFFC49A58);
        context.fill(x + 12, y + 12, x + 16, y + 52, 0xFFC49A58);

        context.drawText(textRenderer, "BOT FARM", x + 28, y + 16, 0xFFF4E8D2, true);
        context.drawText(textRenderer, "ПАНЕЛЬ МОДУЛЕЙ  /  1.21.4", x + 28, y + 37, 0xFF9BA8B8, false);

        context.fill(right - 66, y + 14, right - 18, y + 50, 0xFF283342);
        context.fill(right - 64, y + 16, right - 20, y + 48, 0xFF1D2936);
        context.drawCenteredTextWithShadow(textRenderer, "BF", right - 42, y + 28, 0xFFE1BC78);

        boolean active = XukashBotClient.enabled() || XukashBotClient.minerEnabled();
        int statusBg = active ? 0xFF25443F : 0xFF29323D;
        int statusFg = active ? 0xFF9BE0C5 : 0xFFB7C2CF;
        context.fill(x + 20, y + 80, right - 20, y + 108, statusBg);
        context.drawCenteredTextWithShadow(textRenderer,
            XukashBotClient.minerEnabled() ? "●  МОДУЛЬ ШАХТЁРА АКТИВЕН"
                : XukashBotClient.enabled() ? "●  АВТОПЕРЕДВИЖЕНИЕ АКТИВНО" : "●  ВСЕ МОДУЛИ ОСТАНОВЛЕНЫ",
            width / 2, y + 90, statusFg);

        context.drawText(textRenderer, "УСТАНОВЛЕННЫЕ МОДУЛИ", x + 20, y + 120, 0xFFE1BC78, true);

        context.fill(x + 20, y + 348, right - 20, y + 349, 0xFF3A4654);
        context.drawText(textRenderer, "ШАХТЁР  /  " + XukashBotClient.minerStatus(),
            x + 20, y + 360, 0xFFC6D1DD, false);
        context.drawCenteredTextWithShadow(textRenderer, "ЧАТ-ПРИВЕТСТВИЕ  ·  КЛАВИША I",
            width / 2, y + 402, 0xFF8997A8);

        super.render(context, mouseX, mouseY, delta);
    }

    private final class CrateButton extends PressableWidget {
        private final Runnable action;
        private final boolean featured;

        CrateButton(int x, int y, int width, int height, String label, Runnable action, boolean featured) {
            super(x, y, width, height, Text.literal(label));
            this.action = action;
            this.featured = featured;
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
            int edge = featured ? 0xFFC49A58 : 0xFF465465;
            int fill = featured
                ? (hovered ? 0xFF55452F : 0xFF35302A)
                : (hovered ? 0xFF354454 : 0xFF27313E);
            int label = featured ? 0xFFFFE8BD : 0xFFE1E7EF;

            context.fill(getX(), getY(), getX() + width, getY() + height, edge);
            context.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, fill);
            context.drawCenteredTextWithShadow(BotScreen.this.textRenderer, getMessage(),
                getX() + width / 2, getY() + (height - 8) / 2, label);
        }
    }
}
