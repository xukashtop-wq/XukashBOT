package top.xukash.xukashbot;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class BotScreen extends Screen {
    private static final int PANEL_WIDTH = 390;
    private static final int PANEL_HEIGHT = 354;
    private static final int CARD_HEIGHT = 46;
    private static final int CARD_GAP = 9;

    public BotScreen() {
        super(Text.literal("Bot Help"));
    }

    private int panelX() { return (this.width - PANEL_WIDTH) / 2; }
    private int panelY() { return Math.max(8, (this.height - PANEL_HEIGHT) / 2); }

    private boolean[] moduleStates() {
        return new boolean[] {
            XukashBotClient.enabled(),
            XukashBotClient.minerEnabled(),
            XukashBotClient.farmerEnabled(),
            XukashBotClient.pvpEnabled()
        };
    }

    private String[] moduleNames() {
        return new String[] {
            "АВТОМАТИЧЕСКАЯ ХОДЬБА",
            "ВСПОМОГАТЕЛЬ В ДОБЫЧЕ РЕСУРСОВ",
            "ВСПОМОГАТЕЛЬ В ФЕРМЕ",
            "ВСПОМОГАТЕЛЬ В PvP"
        };
    }

    private String[] moduleDescriptions() {
        return new String[] {
            "Автономное перемещение по местности",
            "Поиск блоков и сбор выпавших ресурсов",
            "Сбор созревших культур на ферме",
            "Помощь в нанесении ударов"
        };
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);

        int px = panelX();
        int py = panelY();

        // Custom client-style shell: midnight glass, restrained neon and no vanilla widgets.
        context.fill(px - 8, py - 8, px + PANEL_WIDTH + 8, py + PANEL_HEIGHT + 8, 0x66000000);
        context.fill(px, py, px + PANEL_WIDTH, py + PANEL_HEIGHT, 0xF20D1220);
        context.fill(px, py, px + PANEL_WIDTH, py + 2, 0xFF5DE4D2);
        context.fill(px, py + 2, px + 3, py + PANEL_HEIGHT - 2, 0xFF6D63FF);
        context.fill(px + PANEL_WIDTH - 3, py + 2, px + PANEL_WIDTH, py + PANEL_HEIGHT - 2, 0xFF252F46);
        context.fill(px + 18, py + 75, px + PANEL_WIDTH - 18, py + 76, 0xFF29354B);

        context.drawText(textRenderer, Text.literal("BOT HELP"), px + 22, py + 18, 0xFFF4FAFF, true);
        context.drawText(textRenderer, Text.literal("ВСПОМОГАТЕЛЬНЫЙ КЛИЕНТ"), px + 22, py + 38, 0xFF73E8DB, false);
        context.drawText(textRenderer, Text.literal("CONTROL CENTER  /  1.21.4"), px + 22, py + 57, 0xFF7787A5, false);

        boolean[] states = moduleStates();
        String[] names = moduleNames();
        String[] descriptions = moduleDescriptions();

        for (int i = 0; i < 4; i++) {
            int cy = py + 88 + i * (CARD_HEIGHT + CARD_GAP);
            boolean active = states[i];
            boolean hovered = mouseX >= px + 17 && mouseX <= px + PANEL_WIDTH - 17
                && mouseY >= cy && mouseY <= cy + CARD_HEIGHT;

            int cardColor = active ? 0xFF202D3B : (hovered ? 0xFF20283A : 0xFF171F30);
            int edgeColor = active ? 0xFF5DE4D2 : (hovered ? 0xFF7770FF : 0xFF303A50);
            context.fill(px + 17, cy, px + PANEL_WIDTH - 17, cy + CARD_HEIGHT, cardColor);
            context.fill(px + 17, cy, px + PANEL_WIDTH - 17, cy + 1, edgeColor);
            context.fill(px + 17, cy, px + 19, cy + CARD_HEIGHT, edgeColor);

            String number = "0" + (i + 1);
            context.drawText(textRenderer, Text.literal(number), px + 29, cy + 8, active ? 0xFF5DE4D2 : 0xFF8794B0, true);
            context.drawText(textRenderer, Text.literal(names[i]), px + 62, cy + 7, 0xFFF0F4FC, true);
            context.drawText(textRenderer, Text.literal(descriptions[i]), px + 62, cy + 24, 0xFF9AA8C1, false);

            int dot = active ? 0xFF5DE4D2 : 0xFF58647D;
            context.fill(px + PANEL_WIDTH - 43, cy + 19, px + PANEL_WIDTH - 35, cy + 27, dot);
            context.drawText(textRenderer, Text.literal(active ? "ON" : "OFF"),
                px + PANEL_WIDTH - 31, cy + 19, active ? 0xFF5DE4D2 : 0xFF7E8AA3, true);
        }

        context.fill(px + 18, py + PANEL_HEIGHT - 39, px + PANEL_WIDTH - 18, py + PANEL_HEIGHT - 38, 0xFF29354B);
        context.drawText(textRenderer, Text.literal("4 MODULES  •  READY"), px + 22, py + PANEL_HEIGHT - 27, 0xFF8290AA, false);
        context.drawText(textRenderer, Text.literal("BOT HELP  /  XK"), px + PANEL_WIDTH - 112, py + PANEL_HEIGHT - 27, 0xFF5DE4D2, false);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
            int px = panelX();
            int py = panelY();
            int left = px + 17;
            int right = px + PANEL_WIDTH - 17;

            if (click.x() >= left && click.x() <= right) {
                for (int i = 0; i < 4; i++) {
                    int top = py + 88 + i * (CARD_HEIGHT + CARD_GAP);
                    if (click.y() >= top && click.y() <= top + CARD_HEIGHT) {
                        switch (i) {
                            case 0 -> XukashBotClient.toggleEnabled();
                            case 1 -> XukashBotClient.toggleMiner();
                            case 2 -> XukashBotClient.toggleFarmer();
                            case 3 -> {
                                if (XukashBotClient.pvpEnabled()) XukashBotClient.togglePvp();
                                else XukashBotClient.startPvpMode(1);
                            }
                        }
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }
}
