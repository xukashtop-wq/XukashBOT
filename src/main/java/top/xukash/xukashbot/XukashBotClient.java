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
    private static int jumpTicks;
    private static int pauseTicks;
    private static int sprintTicks;
    private static boolean turning;
    private static boolean sprinting;

    private static final float MAX_TURN = 0.72F;
    private static final int MIN_DECISION = 100;
    private static final int MAX_DECISION = 200;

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

            if (jumpTicks > 0) jumpTicks--;
            client.options.jumpKey.setPressed(jumpTicks > 0);

            if (pauseTicks > 0) pauseTicks--;
            if (sprintTicks > 0) sprintTicks--;
            sprinting = sprintTicks > 0 && player.isOnGround();
            client.options.sprintKey.setPressed(sprinting);

            // Slightly vary walking rhythm instead of holding every movement key constantly.
            if (pauseTicks == 0 && RANDOM.nextInt(900) == 0) pauseTicks = 3 + RANDOM.nextInt(8);

            double radians = Math.toRadians(yaw);
            double forwardX = -Math.sin(radians);
            double forwardZ = Math.cos(radians);
            BlockPos ahead = BlockPos.ofFloored(player.getX() + forwardX * 0.72, player.getY(), player.getZ() + forwardZ * 0.72);
            BlockPos head = ahead.up();
            BlockPos floor = ahead.down();

            boolean feetBlocked = !client.world.getBlockState(ahead).getCollisionShape(client.world, ahead).isEmpty();
            boolean headBlocked = !client.world.getBlockState(head).getCollisionShape(client.world, head).isEmpty();
            boolean noFloor = client.world.getBlockState(floor).getCollisionShape(client.world, floor).isEmpty();

            if (player.isOnGround() && (feetBlocked || noFloor) && !turning) {
                if (feetBlocked && !headBlocked && RANDOM.nextFloat() < 0.58F) {
                    // A short, ordinary jump key press for a one-block step.
                    jumpTicks = 3;
                } else {
                    targetYaw = yaw + (RANDOM.nextBoolean() ? 1 : -1) * (38.0F + RANDOM.nextFloat() * 48.0F);
                    turning = true;
                    decisionTicks = 35 + RANDOM.nextInt(35);
                }
            }

            // Long, calm stretches of walking with occasional small route corrections.
            if (!turning && --decisionTicks <= 0) {
                float angle = RANDOM.nextFloat() < 0.68F
                    ? 12.0F + RANDOM.nextFloat() * 25.0F
                    : 28.0F + RANDOM.nextFloat() * 42.0F;
                targetYaw = yaw + (RANDOM.nextBoolean() ? angle : -angle);
                turning = true;
                decisionTicks = MIN_DECISION + RANDOM.nextInt(MAX_DECISION - MIN_DECISION + 1);
                if (RANDOM.nextFloat() < 0.16F) pauseTicks = 4 + RANDOM.nextInt(9);
                if (RANDOM.nextFloat() < 0.22F) sprintTicks = 25 + RANDOM.nextInt(55);
            }

            // Ease into and out of turns; cap angular velocity to avoid camera snaps.
            if (turning) {
                float difference = wrapDegrees(targetYaw - yaw);
                float step = Math.min(MAX_TURN, Math.max(0.10F, Math.abs(difference) * 0.12F));
                if (Math.abs(difference) <= 0.35F) {
                    turning = false;
                } else {
                    player.setYaw(yaw + Math.copySign(step, difference));
                }
            }

            boolean moving = pauseTicks == 0;
            client.options.forwardKey.setPressed(moving);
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

    public static boolean enabled() { return enabled; }

    public static void toggleEnabled() {
        enabled = !enabled;
        if (!enabled) release();
        turning = false;
        decisionTicks = 0;
        jumpTicks = 0;
        pauseTicks = 0;
        sprintTicks = 0;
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