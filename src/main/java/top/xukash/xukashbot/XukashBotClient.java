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
    private static final Random RANDOM = new Random();

    private static float targetYaw;
    private static int directionTimer;
    private static int jumpPulseTicks;
    private static boolean turning;

    private static final float MAX_TURN_PER_TICK = 1.15F;
    private static final int MIN_DIRECTION_TIME = 100;
    private static final int MAX_DIRECTION_TIME = 190;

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
            if (jumpPulseTicks > 0) jumpPulseTicks--;
            client.options.jumpKey.setPressed(jumpPulseTicks > 0);

            float yaw = player.getYaw();
            if (!turning && --directionTimer <= 0) {
                targetYaw = yaw + (RANDOM.nextBoolean() ? 1 : -1) * (22.0F + RANDOM.nextFloat() * 38.0F);
                turning = true;
                directionTimer = MIN_DIRECTION_TIME + RANDOM.nextInt(MAX_DIRECTION_TIME - MIN_DIRECTION_TIME + 1);
            }

            // Проверяем пространство перед игроком, не меняя направление мгновенно.
            double radians = Math.toRadians(yaw);
            double forwardX = -Math.sin(radians);
            double forwardZ = Math.cos(radians);
            BlockPos feetAhead = BlockPos.ofFloored(
                player.getX() + forwardX * 0.75, player.getY(), player.getZ() + forwardZ * 0.75
            );
            BlockPos headAhead = feetAhead.up();
            BlockPos floorAhead = feetAhead.down();

            boolean wallAhead = !client.world.getBlockState(feetAhead).getCollisionShape(client.world, feetAhead).isEmpty()
                || !client.world.getBlockState(headAhead).getCollisionShape(client.world, headAhead).isEmpty();
            boolean safeFloor = !client.world.getBlockState(floorAhead).getCollisionShape(client.world, floorAhead).isEmpty();

            if (!turning && player.isOnGround()) {
                if (wallAhead) {
                    targetYaw = yaw + (RANDOM.nextBoolean() ? 1 : -1) * (55.0F + RANDOM.nextFloat() * 25.0F);
                    turning = true;
                    directionTimer = MIN_DIRECTION_TIME;
                    // Короткое нажатие обычной клавиши прыжка вместо прямого импульса.
                    if (client.world.getBlockState(feetAhead).getCollisionShape(client.world, feetAhead).isEmpty() == false
                        && client.world.getBlockState(headAhead).getCollisionShape(client.world, headAhead).isEmpty()) {
                        jumpPulseTicks = 1;
                    }
                } else if (!safeFloor) {
                    targetYaw = yaw + (RANDOM.nextBoolean() ? 1 : -1) * (65.0F + RANDOM.nextFloat() * 20.0F);
                    turning = true;
                    directionTimer = MIN_DIRECTION_TIME;
                }
            }

            // Поворот ограничен небольшим углом за тик: без рывков и скачков камеры.
            if (turning) {
                float difference = wrapDegrees(targetYaw - yaw);
                if (Math.abs(difference) <= MAX_TURN_PER_TICK) {
                    player.setYaw(targetYaw);
                    turning = false;
                } else {
                    player.setYaw(yaw + Math.copySign(MAX_TURN_PER_TICK, difference));
                }
            }

            client.options.forwardKey.setPressed(true);
            client.options.backKey.setPressed(false);
            client.options.leftKey.setPressed(false);
            client.options.rightKey.setPressed(false);
            client.options.attackKey.setPressed(false);
            client.options.useKey.setPressed(false);
        });
    }

    private static float wrapDegrees(float angle) {
        angle %= 360.0F;
        if (angle >= 180.0F) angle -= 360.0F;
        if (angle < -180.0F) angle += 360.0F;
        return angle;
    }

    public static boolean enabled() {
        return enabled;
    }

    public static void toggleEnabled() {
        enabled = !enabled;
        if (!enabled) release();
        turning = false;
        directionTimer = 0;
        jumpPulseTicks = 0;
    }

    public static void release() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        client.options.forwardKey.setPressed(false);
        client.options.backKey.setPressed(false);
        client.options.leftKey.setPressed(false);
        client.options.rightKey.setPressed(false);
        client.options.jumpKey.setPressed(false);
        client.options.attackKey.setPressed(false);
        client.options.useKey.setPressed(false);
    }
}