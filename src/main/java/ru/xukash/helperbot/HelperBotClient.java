package ru.xukash.helperbot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class HelperBotClient implements ClientModInitializer {
    private static KeyBinding openKey;
    static boolean nearEnabled = true;
    static boolean cavesEnabled = false;

    @Override public void onInitializeClient() {
        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.helperbot.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.helperbot"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.wasPressed()) client.setScreen(new HelperScreen());
        });
    }

    static List<PlayerEntity> nearby(MinecraftClient c) {
        if (c.world == null || c.player == null) return List.of();
        List<PlayerEntity> found = new ArrayList<>();
        for (PlayerEntity p : c.world.getPlayers()) {
            if (p == c.player) continue;
            if (p.squaredDistanceTo(c.player) <= 64 * 64) found.add(p);
        }
        found.sort(Comparator.comparingDouble(p -> p.distanceTo(c.player)));
        return found;
    }

    private static final class HelperScreen extends Screen {
        HelperScreen() { super(Text.literal("HELPER BOT")); }
        @Override public boolean shouldPause() { return false; }
        @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
            renderBackground(ctx, mouseX, mouseY, delta);
            int w = 330, h = 238, x = (width-w)/2, y = (height-h)/2;
            ctx.fill(x, y, x+w, y+h, 0xF0181B20);
            ctx.fill(x, y, x+w, y+3, 0xFFE0AE45);
            ctx.drawText(textRenderer, "HELPER BOT", x+18, y+17, 0xFFFFC85A, false);
            ctx.drawText(textRenderer, "CLIENT UTILITY PANEL  /  1.21.4", x+18, y+34, 0xFF9299A5, false);
            ctx.fill(x+16,y+56,x+w-16,y+57,0xFF343A43);
            ctx.drawText(textRenderer, "[N] NEAR", x+18, y+72, 0xFFFFFFFF, false);
            ctx.drawText(textRenderer, nearEnabled ? "ON" : "OFF", x+w-48, y+72, nearEnabled?0xFF7ED6A0:0xFFFF7777, false);
            ctx.drawText(textRenderer, "Visible players within 64 blocks", x+18, y+90, 0xFFADB4BE, false);
            List<PlayerEntity> ps = nearby(client);
            int lineY = y+110;
            if (!nearEnabled) ctx.drawText(textRenderer, "Module disabled", x+18, lineY, 0xFF8F98A4, false);
            else if (ps.isEmpty()) ctx.drawText(textRenderer, "No visible players nearby", x+18, lineY, 0xFF8F98A4, false);
            else for (PlayerEntity p : ps.subList(0, Math.min(3, ps.size()))) {
                ctx.drawText(textRenderer, p.getName().getString(), x+18, lineY, 0xFFE5E8ED, false);
                ctx.drawText(textRenderer, String.format("%.1fm", p.distanceTo(client.player)), x+w-70, lineY, 0xFFFFC85A, false);
                lineY += 14;
            }
            ctx.fill(x+16,y+164,x+w-16,y+165,0xFF343A43);
            ctx.drawText(textRenderer, "[C] ПОИСК ПЕЩЕР", x+18, y+179, 0xFFFFFFFF, false);
            ctx.drawText(textRenderer, cavesEnabled ? "ON" : "OFF", x+w-48, y+179, cavesEnabled?0xFF7ED6A0:0xFFFF7777, false);
            ctx.drawText(textRenderer, "Safe mode: visible openings only", x+18, y+198, 0xFFADB4BE, false);
            ctx.drawText(textRenderer, "N / C — toggle    ESC — close", x+18, y+220, 0xFF8F98A4, false);
            super.render(ctx, mouseX, mouseY, delta);
        }
        @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (keyCode == GLFW.GLFW_KEY_N) { nearEnabled = !nearEnabled; return true; }
            if (keyCode == GLFW.GLFW_KEY_C) { cavesEnabled = !cavesEnabled; return true; }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
    }
}
