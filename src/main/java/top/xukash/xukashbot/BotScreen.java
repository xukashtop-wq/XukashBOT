package top.xukash.xukashbot;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

public class BotScreen extends Screen {
    public BotScreen() {
        super(Text.literal("XUKASH BOT"));
    }

    @Override
    protected void init() {
        int w = 220;
        int x = (this.width - w) / 2;
        int y = (this.height - 20) / 2;
        addDrawableChild(ButtonWidget.builder(
            Text.literal(XukashBotClient.enabled() ? "Остановить ходьбу" : "Запустить ходьбу"),
            button -> {
                XukashBotClient.toggleEnabled();
                if (client != null) client.setScreen(new BotScreen());
            }).dimensions(x, y, w, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("XUKASH BOT"),
            width / 2, (height - 50) / 2, 0xFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }
}
