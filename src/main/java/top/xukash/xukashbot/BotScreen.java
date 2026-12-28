package top.xukash.xukashbot;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.text.Text;

public class BotScreen extends Screen {
    private static final int PANEL_WIDTH = 620;
    private static final int PANEL_HEIGHT = 390;

    public BotScreen() {
        super(Text.literal("BOT FARM"));
    }

    private int panelWidth() { return Math.min(PANEL_WIDTH, Math.max(300, width - 24)); }
    private int panelX() { return (width - panelWidth()) / 2; }
    private int panelY() { return Math.max(8, (height - PANEL_HEIGHT) / 2); }
    private int contentX() { return panelX() + 154; }
    private int contentWidth() { return panelWidth() - 174; }

    @Override
    protected void init() {
        clearChildren();
        int x = contentX();
        int w = contentWidth();
        int y = panelY() + 152;
        int gap = 10;
        int half = (w - gap) / 2;

        addDrawableChild(new CrateButton(x, y, half, 38,
            XukashBotClient.enabled() ? "■  ОСТАНОВИТЬ ХОДЬБУ" : "▶  ЗАПУСТИТЬ ХОДЬБУ",
            () -> { XukashBotClient.toggleEnabled(); refresh(); }, true));

        addDrawableChild(new CrateButton(x + half + gap, y, half, 38,
            XukashBotClient.minerEnabled() ? "■  ОСТАНОВИТЬ ШАХТЁРА" : "⛏  ЗАПУСТИТЬ ШАХТЁРА",
            () -> { XukashBotClient.toggleMiner(); refresh(); }, true));

        addDrawableChild(new CrateButton(x, y + 50, half, 34,
            "ТРОПИНКИ  ·  " + (XukashBotClient.trailFollowing() ? "ВКЛ" : "ВЫКЛ"),
            () -> { XukashBotClient.toggleTrailFollowing(); refresh(); }, false));

        addDrawableChild(new CrateButton(x + half + gap, y + 50, half, 34,
            "СПРИНТ  ·  " + (XukashBotClient.sprintEnabled() ? "ВКЛ" : "ВЫКЛ"),
            () -> { XukashBotClient.toggleSprint(); refresh(); }, false));

        addDrawableChild(new CrateButton(x, y + 112, w, 34,
            "ЗАКРЫТЬ МЕНЮ", this::close, false));
    }

    private void refresh() {
        if (client != null) client.setScreen(new BotScreen());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);

        int x = panelX();
        int y = panelY();
        int w = panelWidth();
        int right = x + w;
        int bottom = y + PANEL_HEIGHT;
        int side = x + 140;
        int mainX = contentX();
        int mainW = contentWidth();

        // Crate-inspired graphite dashboard with gold trim and clear module cards.
        context.fill(x - 4, y - 4, right + 4, bottom + 4, 0xFF080B10);
        context.fill(x - 2, y - 2, right + 2, bottom + 2, 0xFFC49A58);
        context.fill(x, y, right, bottom, 0xFF171D27);
        context.fill(x, y, right, y + 72, 0xFF10151E);
        context.fill(x, y + 70, right, y + 73, 0xFFC49A58);
        context.fill(x, y + 73, side, bottom, 0xFF111720);
        context.fill(side - 1, y + 73, side + 1, bottom, 0xFF303A49);

        // Brand header
        context.drawText(textRenderer, "♛", x + 18, y + 17, 0xFFE0B65F, true);
        context.drawText(textRenderer, "BOT FARM", x + 48, y + 14, 0xFFF4E8D2, true);
        context.drawText(textRenderer, "ТВОЙ ПОМОЩНИК В ИГРЕ", x + 49, y + 37, 0xFF9BA8B8, false);
        context.fill(right - 178, y + 17, right - 58, y + 54, 0xFF202A36);
        context.drawText(textRenderer, "●", right - 166, y + 29, 0xFF69C88C, true);
        context.drawText(textRenderer,
            (XukashBotClient.enabled() || XukashBotClient.minerEnabled()) ? "АКТИВЕН" : "ВЫКЛЮЧЕН",
            right - 151, y + 29, 0xFFE0E6ED, false);
        context.fill(right - 48, y + 17, right - 16, y + 54, 0xFF283342);
        context.drawCenteredTextWithShadow(textRenderer, "⚙", right - 32, y + 29, 0xFFE1BC78);

        // Sidebar navigation
        context.drawText(textRenderer, "МОДУЛИ", x + 16, y + 91, 0xFFE1BC78, true);
        drawNav(context, x + 12, y + 112, 116, "⌂  Главная", true);
        drawNav(context, x + 12, y + 151, 116, "⛏  Шахтёр", false);
        drawNav(context, x + 12, y + 190, 116, "♣  Ферма", false);
        drawNav(context, x + 12, y + 229, 116, "⚙  Настройки", false);
        drawNav(context, x + 12, y + 268, 116, "ⓘ  Инфо", false);
        context.drawText(textRenderer, "BOT FARM  ·  1.21.4", x + 14, bottom - 25, 0xFF738193, false);

        // Main content title and status
        context.drawText(textRenderer, "ПАНЕЛЬ УПРАВЛЕНИЯ", mainX, y + 91, 0xFFF0F3F7, true);
        context.drawText(textRenderer, "Выбери режим работы бота", mainX, y + 108, 0xFF98A5B5, false);

        int cardTop = y + 130;
        int gap = 10;
        int cardW = (mainW - gap) / 2;
        drawModuleCard(context, mainX, cardTop, cardW, 92, "ХОДЬБА",
            "Самостоятельное движение", "Обход препятствий и тропинки",
            XukashBotClient.enabled() ? "АКТИВЕН" : "ГОТОВ",
            XukashBotClient.enabled() ? 0xFF8DD9A9 : 0xFFB7C2CF, 0xFFBE9656);
        drawModuleCard(context, mainX + cardW + gap, cardTop, cardW, 92, "ШАХТЁР",
            "Камень и руды в шахте", XukashBotClient.minerStatus(),
            XukashBotClient.minerEnabled() ? "АКТИВЕН" : "ГОТОВ",
            XukashBotClient.minerEnabled() ? 0xFF8DD9A9 : 0xFFB7C2CF, 0xFFBE9656);

        int farmTop = cardTop + 102;
        drawModuleCard(context, mainX, farmTop, mainW, 62, "ФЕРМА",
            "Сбор культур и сдача урожая NPC", "МОДУЛЬ В ПЛАНАХ",
            0xFFE1BC78, 0xFF465465);

        context.fill(mainX, bottom - 34, right - 16, bottom - 33, 0xFF354252);
        context.drawText(textRenderer, "БЫСТРЫЕ ДЕЙСТВИЯ", mainX, bottom - 23, 0xFF9BA8B8, false);

        super.render(context, mouseX, mouseY, delta);
    }

    private void drawNav(DrawContext context, int x, int y, int w, String label, boolean selected) {
        int edge = selected ? 0xFFD4A94F : 0xFF303A49;
        int fill = selected ? 0xFF49391F : 0xFF202936;
        context.fill(x, y, x + w, y + 32, edge);
        context.fill(x + 1, y + 1, x + w - 1, y + 31, fill);
        context.drawText(textRenderer, label, x + 10, y + 11,
            selected ? 0xFFFFE5A8 : 0xFFB9C3CF, false);
    }

    private void drawModuleCard(DrawContext context, int x, int y, int w, int h,
                                String title, String line1, String line2,
                                String status, int statusColor, int accent) {
        context.fill(x, y, x + w, y + h, 0xFF0D121A);
        context.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF222B38);
        context.fill(x + 1, y + 1, x + 4, y + h - 1, accent);
        context.drawText(textRenderer, title, x + 12, y + 9, 0xFFF2E5CE, true);
        context.drawText(textRenderer, line1, x + 12, y + 27, 0xFFCFD7E1, false);
        context.drawText(textRenderer, line2, x + 12, y + 42, 0xFF96A3B3, false);
        context.drawText(textRenderer, status, x + 12, y + h - 16, statusColor, true);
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
