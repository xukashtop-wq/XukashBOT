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
    private static int decisionTicks;
    private static int jumpHoldTicks;
    private static int jumpCooldown;
    private static int pauseTicks;
    private static int sprintTicks;
    private static int blockedTicks;
    private static boolean turning;
    private static double lastX, lastZ;

    private static final float MAX_TURN = 0.38F;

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
            float yaw = player.getYaw();

            if (jumpCooldown > 0) jumpCooldown--;
            if (pauseTicks > 0) pauseTicks--;
            if (sprintTicks > 0) sprintTicks--;

            double radians = Math.toRadians(yaw);
            double forwardX = -Math.sin(radians);
            double forwardZ = Math.cos(radians);
            BlockPos ahead = BlockPos.ofFloored(player.getX() + forwardX * 0.62, player.getY(), player.getZ() + forwardZ * 0.62);
            BlockPos head = ahead.up();
            BlockPos upper = head.up();
            BlockPos floor = ahead.down();

            boolean feetBlocked = collides(client, ahead);
            boolean headBlocked = collides(client, head);
            boolean upperBlocked = collides(client, upper);
            boolean floorSafe = !client.world.getBlockState(floor).getCollisionShape(client.world, floor).isEmpty();
            boolean oneBlockStep = feetBlocked && !headBlocked && !upperBlocked && floorSafe;

            double moved = Math.hypot(player.getX() - lastX, player.getZ() - lastZ);
            if (moved < 0.012 && player.isOnGround()) blockedTicks++;
            else blockedTicks = 0;
            lastX = player.getX();
            lastZ = player.getZ();

            if (player.isOnGround() && jumpCooldown == 0 &&
                (oneBlockStep || (blockedTicks >= 5 && feetBlocked && !headBlocked && !upperBlocked))) {
                jumpHoldTicks = 9;
                jumpCooldown = 18;
                blockedTicks = 0;
            }
            if (jumpHoldTicks > 0) jumpHoldTicks--;
            client.options.jumpKey.setPressed(jumpHoldTicks > 0);

            // Turn only when genuinely blocked; preserve the current route otherwise.
            if (blockedTicks >= 28 && !turning) {
                targetYaw = yaw + (RANDOM.nextBoolean() ? 1 : -1) * (32.0F + RANDOM.nextFloat() * 18.0F);
                turning = true;
                decisionTicks = 600;
                blockedTicks = 0;
            }

            // Very infrequent, tiny heading corrections. Long forward stretches are the default.
            if (!turning && --decisionTicks <= 0) {
                float angle = 4.0F + RANDOM.nextFloat() * 8.0F;
                targetYaw = yaw + (RANDOM.nextBoolean() ? angle : -angle);
                turning = true;
                decisionTicks = 500 + RANDOM.nextInt(401); // about 25–45 seconds
                if (RANDOM.nextFloat() < 0.035F) pauseTicks = 2 + RANDOM.nextInt(4);
                if (RANDOM.nextFloat() < 0.08F) sprintTicks = 45 + RANDOM.nextInt(65);
            }

            if (turning) {
                float difference = wrapDegrees(targetYaw - yaw);
                float step = Math.min(MAX_TURN, Math.max(0.06F, Math.abs(difference) * 0.075F));
                if (Math.abs(difference) <= 0.22F) turning = false;
                else player.setYaw(yaw + Math.copySign(step, difference));
            }

            client.options.forwardKey.setPressed(pauseTicks == 0);
            client.options.backKey.setPressed(false);
            client.options.leftKey.setPressed(false);
            client.options.rightKey.setPressed(false);
            client.options.sprintKey.setPressed(sprintTicks > 0 && player.isOnGround());
            client.options.attackKey.setPressed(false);
            client.options.useKey.setPressed(false);
        });
    }

    private static boolean collides(MinecraftClient client, BlockPos pos) {
        return !client.world.getBlockState(pos).getCollisionShape(client.world, pos).isEmpty();
    }

    private static float wrapDegrees(float angle) {
        angle %= 360.0F;
        if (angle >= 180.0F) angle -= 360.0F;
        if (angle < -180.0F) angle += 360.0F;
        return angle;
    }

    public static boolean enabled() { return enabled; }

    public static void toggleEnabled() {
        enabled = !enabled;
        if (!enabled) release();
        turning = false;
        decisionTicks = 0;
        jumpHoldTicks = 0;
        jumpCooldown = 0;
        pauseTicks = 0;
        sprintTicks = 0;
        blockedTicks = 0;
        lastX = lastZ = 0;
    }

    public static void release() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        client.options.forwardKey.setPressed(false);
        client.options.backKey.setPressed(false);
        client.options.leftKey.setPressed(false);
        client.options.rightKey.setPressed(false);
        client.options.jumpKey.setPressed(false);
        client.options.sprintKey.setPressed(false);
        client.options.attackKey.setPressed(false);
        client.options.useKey.setPressed(false);
    }
}