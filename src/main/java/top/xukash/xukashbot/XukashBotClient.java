package top.xukash.xukashbot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;
import java.util.Random;

public class XukashBotClient implements ClientModInitializer {
    private static KeyBinding menuKey;
    private static boolean enabled = false;
    private static int ticks = 0;
    private static int turnTicks = 0;
    private static int jumpCooldown = 0;
    private static int strafeTicks = 0;
    private static int strafeDirection = 0;
    private static final Random RANDOM = new Random();

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.xukashbot.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.xukashbot.main")
        );
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) client.setScreen(new BotScreen());
            if (!enabled || client.player == null || client.world == null || client.currentScreen != null) {
                if (!enabled || client.player == null || client.currentScreen != null) release();
                return;
            }

            var player = client.player;
            ticks++;
            if (jumpCooldown > 0) jumpCooldown--;

            // Периодически меняет направление, чтобы персонаж не шёл по одной прямой.
            if (++turnTicks >= 45 + RANDOM.nextInt(75)) {
                turnTicks = 0;
                player.setYaw(player.getYaw() + (RANDOM.nextBoolean() ? 1 : -1) * (25.0F + RANDOM.nextFloat() * 75.0F));
            }

            double radians = Math.toRadians(player.getYaw());
            double forwardX = -Math.sin(radians);
            double forwardZ = Math.cos(radians);
            BlockPos ahead = BlockPos.ofFloored(player.getX() + forwardX * 0.8, player.getY(), player.getZ() + forwardZ * 0.8);
            BlockPos aboveAhead = ahead.up();
            BlockPos floorAhead = ahead.down();

            boolean obstacle = !client.world.getBlockState(ahead).isAir()
                || !client.world.getBlockState(aboveAhead).isAir();
            boolean edge = client.world.getBlockState(floorAhead).isAir();

            // При стене или опасном крае — прыжок и поворот в сторону.
            if ((player.horizontalCollision || obstacle) && player.isOnGround()) {
                player.jump();
                player.setYaw(player.getYaw() + (RANDOM.nextBoolean() ? 90.0F : -90.0F) + RANDOM.nextFloat() * 35.0F);
                strafeTicks = 12;
                strafeDirection = RANDOM.nextBoolean() ? 1 : -1;
                turnTicks = 0;
            } else if (edge) {
                player.setYaw(player.getYaw() + (RANDOM.nextBoolean() ? 105.0F : -105.0F));
                strafeTicks = 0;
                turnTicks = 0;
            }

            // Самостоятельные небольшие прыжки через случайные промежутки.
            if (player.isOnGround() && jumpCooldown == 0 && ticks % (55 + RANDOM.nextInt(50)) == 0) {
                player.jump();
                jumpCooldown = 35;
            }

            client.options.forwardKey.setPressed(true);
            client.options.backKey.setPressed(false);
            client.options.leftKey.setPressed(strafeTicks > 0 && strafeDirection < 0);
            client.options.rightKey.setPressed(strafeTicks > 0 && strafeDirection > 0);
            if (strafeTicks > 0) strafeTicks--;
            client.options.jumpKey.setPressed(false);
            client.options.attackKey.setPressed(false);
            client.options.useKey.setPressed(false);
        });
    }

    public static boolean enabled() { return enabled; }
    public static void toggleEnabled() {
        enabled = !enabled;
        if (!enabled) release();
        ticks = 0;
        turnTicks = 0;
    }

    public static void release() {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null) return;
        c.options.forwardKey.setPressed(false);
        c.options.backKey.setPressed(false);
        c.options.leftKey.setPressed(false);
        c.options.rightKey.setPressed(false);
        c.options.jumpKey.setPressed(false);
    }
}
