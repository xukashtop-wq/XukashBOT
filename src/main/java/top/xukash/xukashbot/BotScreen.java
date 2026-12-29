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
        int y = Math.max(34, (this.height - 190) / 2);

        addDrawableChild(ButtonWidget.builder(
            Text.literal(XukashBotClient.enabled() ? "Остановить ходьбу" : "Запустить ходьбу"),
            button -> { XukashBotClient.toggleEnabled(); refresh(); })
            .dimensions(x, y, w, 20).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal(XukashBotClient.minerEnabled() ? "Остановить шахтёра" : "Запустить шахтёра"),
            button -> { XukashBotClient.toggleMiner(); refresh(); })
            .dimensions(x, y + 26, w, 20).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal("Тропинки: " + (XukashBotClient.trailFollowing() ? "ВКЛ" : "ВЫКЛ")),
            button -> { XukashBotClient.toggleTrailFollowing(); refresh(); })
            .dimensions(x, y + 52, w, 20).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal("Спринт: " + (XukashBotClient.sprintEnabled() ? "ВКЛ" : "ВЫКЛ")),
            button -> { XukashBotClient.toggleSprint(); refresh(); })
            .dimensions(x, y + 78, w, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"),
            button -> close()).dimensions(x, y + 112, w, 20).build());
    }

    private void refresh() {
        if (client != null) client.setScreen(new BotScreen());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        int x = (width - 250) / 2;
        int y = Math.max(12, (height - 225) / 2);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("XUKASH BOT"),
            width / 2, y, 0xFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer,
            Text.literal(XukashBotClient.minerStatus()), width / 2, y + 145, 0xAAAAAA);
        super.render(context, mouseX, mouseY, delta);
    }
}
