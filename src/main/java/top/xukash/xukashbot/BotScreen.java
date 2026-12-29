package top.xukash.xukashbot;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class BotScreen extends Screen {
    private static final int PANEL_WIDTH = 520;
    private static final int PANEL_HEIGHT = 390;
    private static final int CARD_HEIGHT = 54;
    private static final int CARD_GAP = 10;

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
        // Draw a crisp, opaque backdrop instead of Minecraft's blurred screen background.
        context.fill(0, 0, this.width, this.height, 0xE6000712);

        int px = panelX();
        int py = panelY();

        // Custom client-style shell: midnight glass, restrained neon and no vanilla widgets.
        context.fill(px - 10, py - 10, px + PANEL_WIDTH + 10, py + PANEL_HEIGHT + 10, 0xFF030711);
        context.fill(px, py, px + PANEL_WIDTH, py + PANEL_HEIGHT, 0xFF111B2B);
        context.fill(px + 5, py + 5, px + PANEL_WIDTH - 5, py + PANEL_HEIGHT - 5, 0xFF151F30);
        context.fill(px, py, px + PANEL_WIDTH, py + 4, 0xFF5DE4D2);
        context.fill(px, py + 4, px + 4, py + PANEL_HEIGHT - 2, 0xFF8177FF);
        context.fill(px + PANEL_WIDTH - 4, py + 4, px + PANEL_WIDTH, py + PANEL_HEIGHT - 2, 0xFF34435D);
        context.fill(px + 24, py + 86, px + PANEL_WIDTH - 24, py + 88, 0xFF34445F);

        context.drawText(textRenderer, Text.literal("BOT HELP"), px + 28, py + 20, 0xFFFFFFFF, true);
        context.drawText(textRenderer, Text.literal("ВСПОМОГАТЕЛЬНЫЙ КЛИЕНТ"), px + 28, py + 43, 0xFF70F5E3, true);
        context.drawText(textRenderer, Text.literal("CONTROL CENTER  /  1.21.4"), px + 28, py + 66, 0xFFB3C0D6, true);

        boolean[] states = moduleStates();
        String[] names = moduleNames();
        String[] descriptions = moduleDescriptions();

        for (int i = 0; i < 4; i++) {
            int cy = py + 101 + i * (CARD_HEIGHT + CARD_GAP);
            boolean active = states[i];
            boolean hovered = mouseX >= px + 22 && mouseX <= px + PANEL_WIDTH - 22
                && mouseY >= cy && mouseY <= cy + CARD_HEIGHT;

            int cardColor = active ? 0xFF1D3440 : (hovered ? 0xFF26364C : 0xFF202C40);
            int edgeColor = active ? 0xFF5DE4D2 : (hovered ? 0xFF9B91FF : 0xFF52627D);
            context.fill(px + 22, cy, px + PANEL_WIDTH - 22, cy + CARD_HEIGHT, cardColor);
            context.fill(px + 22, cy, px + PANEL_WIDTH - 22, cy + 2, edgeColor);
            context.fill(px + 22, cy, px + 25, cy + CARD_HEIGHT, edgeColor);

            String number = "0" + (i + 1);
            context.drawText(textRenderer, Text.literal(number), px + 36, cy + 11, active ? 0xFF72F4E0 : 0xFFB8C6DC, true);
            context.drawText(textRenderer, Text.literal(names[i]), px + 78, cy + 9, 0xFFFFFFFF, true);
            context.drawText(textRenderer, Text.literal(descriptions[i]), px + 78, cy + 29, 0xFFC2CEE0, true);

            // High-contrast status pill: green when enabled, red when disabled.
            int statusLeft = px + PANEL_WIDTH - 78;
            int statusRight = px + PANEL_WIDTH - 32;
            int statusTop = cy + 16;
            int statusBottom = cy + 39;
            int statusBg = active ? 0xFF145C43 : 0xFF702B3B;
            int statusEdge = active ? 0xFF43F2A5 : 0xFFFF6378;
            int statusText = active ? 0xFFB0FFD2 : 0xFFFFC0C9;
            String status = active ? "ON" : "OFF";
            context.fill(statusLeft, statusTop, statusRight, statusBottom, statusBg);
            context.fill(statusLeft, statusTop, statusRight, statusTop + 1, statusEdge);
            int statusTextX = statusLeft + (statusRight - statusLeft - textRenderer.getWidth(status)) / 2;
            int statusTextY = cy + 24;
            context.drawText(textRenderer, Text.literal(status), statusTextX, statusTextY, statusText, true);
        }

        context.fill(px + 24, py + PANEL_HEIGHT - 47, px + PANEL_WIDTH - 24, py + PANEL_HEIGHT - 45, 0xFF34445F);
        context.drawText(textRenderer, Text.literal("4 MODULES  •  READY"), px + 28, py + PANEL_HEIGHT - 32, 0xFFB3C0D6, true);
        context.drawText(textRenderer, Text.literal("BOT HELP  /  XK"), px + PANEL_WIDTH - 140, py + PANEL_HEIGHT - 32, 0xFF70F5E3, true);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int px = panelX();
            int py = panelY();
            int left = px + 22;
            int right = px + PANEL_WIDTH - 22;

            if (mouseX >= left && mouseX <= right) {
                for (int i = 0; i < 4; i++) {
                    int top = py + 101 + i * (CARD_HEIGHT + CARD_GAP);
                    if (mouseY >= top && mouseY <= top + CARD_HEIGHT) {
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
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
