package top.xukash.xukashbot;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.text.Text;

public class BotScreen extends Screen {
    private static final int PANEL_WIDTH = 520;
    private static final int PANEL_HEIGHT = 360;

    public BotScreen() {
        super(Text.literal("BOT FARM"));
    }

    private int panelWidth() { return Math.min(PANEL_WIDTH, Math.max(280, width - 32)); }
    private int panelHeight() { return Math.min(PANEL_HEIGHT, Math.max(300, height - 24)); }
    private int panelX() { return (width - panelWidth()) / 2; }
    private int panelY() { return (height - panelHeight()) / 2; }
    private int contentX() { return panelX() + 132; }
    private int contentWidth() { return panelWidth() - 148; }

    @Override
    protected void init() {
        clearChildren();
        int x = contentX();
        int w = contentWidth();
        int gap = 8;
        int half = (w - gap) / 2;
        int y = panelY() + panelHeight() - 130;

        addDrawableChild(new CrateButton(x, y, half, 32,
            XukashBotClient.enabled() ? "■  ОСТАНОВИТЬ ХОДЬБУ" : "▶  ЗАПУСТИТЬ ХОДЬБУ",
            () -> { XukashBotClient.toggleEnabled(); refresh(); }, true));
        addDrawableChild(new CrateButton(x + half + gap, y, half, 32,
            XukashBotClient.minerEnabled() ? "■  ОСТАНОВИТЬ ШАХТЁРА" : "⛏  ЗАПУСТИТЬ ШАХТЁРА",
            () -> { XukashBotClient.toggleMiner(); refresh(); }, true));

        addDrawableChild(new CrateButton(x, y + 39, half, 30,
            "ТРОПИНКИ  ·  " + (XukashBotClient.trailFollowing() ? "ВКЛ" : "ВЫКЛ"),
            () -> { XukashBotClient.toggleTrailFollowing(); refresh(); }, false));
        addDrawableChild(new CrateButton(x + half + gap, y + 39, half, 30,
            "СПРИНТ  ·  " + (XukashBotClient.sprintEnabled() ? "ВКЛ" : "ВЫКЛ"),
            () -> { XukashBotClient.toggleSprint(); refresh(); }, false));
        addDrawableChild(new CrateButton(x, y + 76, w, 30, "ЗАКРЫТЬ МЕНЮ", this::close, false));
    }

    private void refresh() {
        if (client != null) client.setScreen(new BotScreen());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        int x = panelX(), y = panelY(), w = panelWidth(), h = panelHeight();
        int right = x + w, bottom = y + h, side = x + 126;
        int mainX = contentX(), mainW = contentWidth();

        context.fill(x - 3, y - 3, right + 3, bottom + 3, 0xFF080B10);
        context.fill(x - 1, y - 1, right + 1, bottom + 1, 0xFFC49A58);
        context.fill(x, y, right, bottom, 0xFF171D27);
        context.fill(x, y, right, y + 52, 0xFF10151E);
        context.fill(x, y + 50, right, y + 53, 0xFFC49A58);
        context.fill(x, y + 53, side, bottom, 0xFF111720);
        context.fill(side - 1, y + 53, side + 1, bottom, 0xFF303A49);

        context.drawText(textRenderer, "♛", x + 15, y + 13, 0xFFE0B65F, true);
        context.drawText(textRenderer, "BOT FARM", x + 42, y + 10, 0xFFF4E8D2, true);
        context.drawText(textRenderer, "ТВОЙ ПОМОЩНИК В ИГРЕ", x + 43, y + 31, 0xFF9BA8B8, false);
        context.fill(right - 150, y + 12, right - 14, y + 44, 0xFF202A36);
        context.drawText(textRenderer, "●", right - 139, y + 23, 0xFF69C88C, true);
        context.drawText(textRenderer,
            (XukashBotClient.enabled() || XukashBotClient.minerEnabled()) ? "АКТИВЕН" : "ВЫКЛЮЧЕН",
            right - 124, y + 23, 0xFFE0E6ED, false);

        context.drawText(textRenderer, "МОДУЛИ", x + 14, y + 75, 0xFFE1BC78, true);
        drawNav(context, x + 8, y + 88, 102, "⌂  Главная", true);
        drawNav(context, x + 8, y + 124, 102, "⛏  Шахтёр", false);
        drawNav(context, x + 8, y + 160, 102, "♣  Ферма", false);
        drawNav(context, x + 8, y + 196, 102, "⚙  Настройки", false);
        context.drawText(textRenderer, "FABRIC  ·  1.21.4", x + 12, bottom - 20, 0xFF738193, false);

        context.drawText(textRenderer, "ПАНЕЛЬ УПРАВЛЕНИЯ", mainX, y + 75, 0xFFF0F3F7, true);
        context.drawText(textRenderer, "Выбери режим работы бота", mainX, y + 92, 0xFF98A5B5, false);

        int cardTop = y + 104, gap = 8, cardW = (mainW - gap) / 2;
        drawModuleCard(context, mainX, cardTop, cardW, 62, "ХОДЬБА",
            "Самостоятельное движение", "Обход препятствий",
            XukashBotClient.enabled() ? "АКТИВЕН" : "ГОТОВ",
            XukashBotClient.enabled() ? 0xFF8DD9A9 : 0xFFB7C2CF, 0xFFBE9656);
        drawModuleCard(context, mainX + cardW + gap, cardTop, cardW, 62, "ШАХТЁР",
            "Камень и руды в шахте", XukashBotClient.minerStatus(),
            XukashBotClient.minerEnabled() ? "АКТИВЕН" : "ГОТОВ",
            XukashBotClient.minerEnabled() ? 0xFF8DD9A9 : 0xFFB7C2CF, 0xFFBE9656);

        drawModuleCard(context, mainX, cardTop + 70, mainW, 42, "ФЕРМА",
            "Сбор культур и сдача урожая NPC", "Модуль будет добавлен позже",
            "В ПЛАНАХ", 0xFFE1BC78, 0xFF465465);
        super.render(context, mouseX, mouseY, delta);
    }

    private void drawNav(DrawContext context, int x, int y, int w, String label, boolean selected) {
        int edge = selected ? 0xFFD4A94F : 0xFF303A49;
        int fill = selected ? 0xFF49391F : 0xFF202936;
        context.fill(x, y, x + w, y + 30, edge);
        context.fill(x + 1, y + 1, x + w - 1, y + 29, fill);
        context.drawText(textRenderer, label, x + 8, y + 10,
            selected ? 0xFFFFE5A8 : 0xFFB9C3CF, false);
    }

    private void drawModuleCard(DrawContext context, int x, int y, int w, int h,
                                String title, String line1, String line2,
                                String status, int statusColor, int accent) {
        context.fill(x, y, x + w, y + h, 0xFF0D121A);
        context.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF222B38);
        context.fill(x + 1, y + 1, x + 4, y + h - 1, accent);
        context.drawText(textRenderer, title, x + 10, y + 7, 0xFFF2E5CE, true);
        context.drawText(textRenderer, line1, x + 10, y + 23, 0xFFCFD7E1, false);
        context.drawText(textRenderer, line2, x + 10, y + 37, 0xFF96A3B3, false);
        context.drawText(textRenderer, status, x + 10, y + h - 14, statusColor, true);
    }

    private final class CrateButton extends PressableWidget {
        private final Runnable action;
        private final boolean featured;

        CrateButton(int x, int y, int width, int height, String label, Runnable action, boolean featured) {
            super(x, y, width, height, Text.literal(label));
            this.action = action;
            this.featured = featured;
        }

        @Override public void onPress() { action.run(); }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            boolean hovered = isHovered();
            int edge = featured ? 0xFFC49A58 : 0xFF465465;
            int fill = featured
                ? (hovered ? 0xFF5A472A : 0xFF3B3021)
                : (hovered ? 0xFF354454 : 0xFF27313E);
            int color = featured ? 0xFFFFE8BD : 0xFFE1E7EF;
            context.fill(getX(), getY(), getX() + width, getY() + height, edge);
            context.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, fill);
            context.drawCenteredTextWithShadow(BotScreen.this.textRenderer, getMessage(),
                getX() + width / 2, getY() + (height - 8) / 2, color);
        }
    }
}
