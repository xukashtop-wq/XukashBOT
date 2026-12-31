package ru.xukash.helperbot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public final class HelperBotClient implements ClientModInitializer {
    private static KeyBinding openKey;
    private static int ticks;
    private static boolean caveFound;
    private static boolean scanComplete;

    @Override
    public void onInitializeClient() {
        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.helperbot.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.helperbot"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.wasPressed()) client.setScreen(new CaveStatusScreen());
            if (client.player == null || client.world == null) {
                scanComplete = false;
                return;
            }
            if (++ticks >= 10) {
                ticks = 0;
                caveFound = detectVisibleCave(client);
                scanComplete = true;
            }
        });
    }

    /*
     * Проверяются только блоки на прямых лучах видимости от глаз игрока.
     * Сканирования скрытых/непрогруженных областей и обхода серверных ограничений нет.
     */
    private static boolean detectVisibleCave(MinecraftClient client) {
        if (client.player == null || client.world == null) return false;

        Vec3d eye = client.player.getCameraPosVec(1.0f);
        for (int yawStep = 0; yawStep < 72; yawStep++) {
            double yaw = Math.PI * 2.0 * yawStep / 72.0;
            for (int pitchStep = -2; pitchStep <= 2; pitchStep++) {
                double pitch = Math.toRadians(pitchStep * 10.0);
                double horizontal = Math.cos(pitch);
                Vec3d direction = new Vec3d(
                    -Math.sin(yaw) * horizontal,
                    -Math.sin(pitch),
                    Math.cos(yaw) * horizontal
                );

                int darkCoveredAir = 0;
                BlockPos previous = BlockPos.ORIGIN;
                for (double distance = 1.0; distance <= 50.0; distance += 0.5) {
                    Vec3d point = eye.add(direction.multiply(distance));
                    BlockPos pos = BlockPos.ofFloored(point);
                    if (pos.equals(previous)) continue;
                    previous = pos;

                    var state = client.world.getBlockState(pos);
                    if (!state.isAir()) break;

                    BlockPos ceiling = pos.up();
                    BlockPos floor = pos.down();
                    boolean enclosedVertically =
                        client.world.getBlockState(ceiling).isOpaqueFullCube(client.world, ceiling)
                        && client.world.getBlockState(floor).isOpaqueFullCube(client.world, floor);

                    if (distance >= 3.0 && enclosedVertically && client.world.getLightLevel(pos) <= 7) {
                        darkCoveredAir++;
                        if (darkCoveredAir >= 3) return true;
                    } else {
                        darkCoveredAir = 0;
                    }
                }
            }
        }
        return false;
    }

    private static final class CaveStatusScreen extends Screen {
        CaveStatusScreen() {
            super(Text.literal("HELPER BOT"));
        }

        @Override
        public boolean shouldPause() {
            return false;
        }

        @Override
        public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
            renderBackground(ctx, mouseX, mouseY, delta);
            int w = 340;
            int h = 142;
            int x = (width - w) / 2;
            int y = (height - h) / 2;

            ctx.fill(x, y, x + w, y + h, 0xF0181B20);
            ctx.fill(x, y, x + w, y + 3, 0xFFE0AE45);
            ctx.drawText(textRenderer, "HELPER BOT", x + 20, y + 18, 0xFFFFC85A, false);
            ctx.drawText(textRenderer, "ПОИСК ПЕЩЕР · РАДИУС 50 БЛОКОВ", x + 20, y + 43, 0xFFADB4BE, false);

            String status = !scanComplete ? "АНАЛИЗ..." : caveFound ? "ПЕЩЕРА ЕСТЬ" : "ПЕЩЕРЫ НЕТ";
            int color = !scanComplete ? 0xFFFFC85A : caveFound ? 0xFF7ED6A0 : 0xFFFF7777;
            ctx.fill(x + 18, y + 66, x + w - 18, y + 112, 0xFF252A31);
            int textWidth = textRenderer.getWidth(status);
            ctx.drawText(textRenderer, status, x + (w - textWidth) / 2, y + 83, color, false);
            ctx.drawText(textRenderer, "Обновление автоматическое · ESC — закрыть", x + 20, y + 123, 0xFF8F98A4, false);
            super.render(ctx, mouseX, mouseY, delta);
        }
    }
}
