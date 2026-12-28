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
    private static int avoidanceTicks;
    private static int strafeTicks;
    private static boolean strafeLeft;
    private static float returnYaw;
    private static boolean turning;
    private static double lastX, lastZ;

    private static final float MAX_TURN = 1.35F;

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
            if (avoidanceTicks > 0) avoidanceTicks--;
            if (strafeTicks > 0) strafeTicks--;

            // Water safety: start swimming upward well before the air meter is empty.
            // Jump is held while submerged so vanilla swimming continuously moves toward the surface.
            boolean inWater = player.isTouchingWater();
            boolean needsAir = inWater && (player.isSubmergedInWater() || player.getAir() < 280);
            if (needsAir) {
                client.options.forwardKey.setPressed(true);
                client.options.backKey.setPressed(false);
                client.options.leftKey.setPressed(false);
                client.options.rightKey.setPressed(false);
                client.options.jumpKey.setPressed(true);
                client.options.sprintKey.setPressed(true);
                client.options.attackKey.setPressed(false);
                client.options.useKey.setPressed(false);
                turning = false;
                strafeTicks = 0;
                jumpHoldTicks = 0;
                blockedTicks = 0;
                return;
            }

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

            // Minimal jump tap for a one-block step.
            if (player.isOnGround() && jumpCooldown == 0 &&
                (oneBlockStep || (blockedTicks >= 5 && feetBlocked && !headBlocked && !upperBlocked))) {
                jumpHoldTicks = 1;
                jumpCooldown = 12;
                blockedTicks = 0;
            }
            client.options.jumpKey.setPressed(jumpHoldTicks > 0);
            if (jumpHoldTicks > 0) jumpHoldTicks--;

            // Detect solid obstacles several blocks ahead and choose the clearer side.
            if (avoidanceTicks == 0 && !turning && obstacleInLane(client, player.getX(), player.getY(), player.getZ(), yaw)) {
                float leftYaw = yaw - 52.0F;
                float rightYaw = yaw + 52.0F;
                int leftScore = laneObstructionScore(client, player.getX(), player.getY(), player.getZ(), leftYaw);
                int rightScore = laneObstructionScore(client, player.getX(), player.getY(), player.getZ(), rightYaw);
                returnYaw = yaw;
                targetYaw = yaw + (leftScore <= rightScore ? -52.0F : 52.0F);
                turning = true;
                avoidanceTicks = 95;
                decisionTicks = 260;
                strafeTicks = 0;
            }

            if (blockedTicks >= 24 && avoidanceTicks == 0 && !turning) {
                returnYaw = yaw;
                targetYaw = yaw + (RANDOM.nextBoolean() ? 1 : -1) * 68.0F;
                turning = true;
                avoidanceTicks = 110;
                blockedTicks = 0;
                strafeTicks = 0;
            }

            if (avoidanceTicks == 1 && !turning) {
                targetYaw = returnYaw;
                turning = true;
            }

            // Shorter, varied travel legs: gentle heading changes every 8–15 seconds.
            if (!turning && avoidanceTicks == 0 && --decisionTicks <= 0) {
                float angle = 12.0F + RANDOM.nextFloat() * 16.0F;
                targetYaw = yaw + (RANDOM.nextBoolean() ? angle : -angle);
                turning = true;
                decisionTicks = 160 + RANDOM.nextInt(141);
                if (RANDOM.nextFloat() < 0.07F) pauseTicks = 3 + RANDOM.nextInt(9);
                if (RANDOM.nextFloat() < 0.12F) sprintTicks = 35 + RANDOM.nextInt(65);
                if (RANDOM.nextFloat() < 0.22F) {
                    strafeLeft = RANDOM.nextBoolean();
                    strafeTicks = 18 + RANDOM.nextInt(28);
                }
            }

            if (turning) {
                float difference = wrapDegrees(targetYaw - yaw);
                float step = Math.min(MAX_TURN, Math.max(0.18F, Math.abs(difference) * 0.18F));
                if (Math.abs(difference) <= 0.22F) turning = false;
                else player.setYaw(yaw + Math.copySign(step, difference));
            }

            client.options.forwardKey.setPressed(pauseTicks == 0);
            client.options.backKey.setPressed(false);
            client.options.leftKey.setPressed(strafeTicks > 0 && strafeLeft && avoidanceTicks == 0);
            client.options.rightKey.setPressed(strafeTicks > 0 && !strafeLeft && avoidanceTicks == 0);
            client.options.sprintKey.setPressed(sprintTicks > 0 && player.isOnGround());
            client.options.attackKey.setPressed(false);
            client.options.useKey.setPressed(false);
        });
    }

    private static boolean obstacleInLane(MinecraftClient client, double x, double y, double z, float yaw) {
        double radians = Math.toRadians(yaw);
        double dx = -Math.sin(radians);
        double dz = Math.cos(radians);
        // Check the full player-width corridor at 4–5 blocks ahead, not just its center.
        for (double distance : new double[]{4.0, 4.75, 5.5}) {
            for (double side : new double[]{-0.38, 0.0, 0.38}) {
                BlockPos feet = BlockPos.ofFloored(
                    x + dx * distance + Math.cos(radians) * side,
                    y,
                    z + dz * distance + Math.sin(radians) * side
                );
                if (collides(client, feet) && collides(client, feet.up())) return true;
            }
        }
        return false;
    }

    private static int laneObstructionScore(MinecraftClient client, double x, double y, double z, float yaw) {
        double radians = Math.toRadians(yaw);
        double dx = -Math.sin(radians);
        double dz = Math.cos(radians);
        int score = 0;
        for (double distance : new double[]{2.0, 3.5, 5.0}) {
            for (double side : new double[]{-0.38, 0.0, 0.38}) {
                BlockPos feet = BlockPos.ofFloored(
                    x + dx * distance + Math.cos(radians) * side,
                    y,
                    z + dz * distance + Math.sin(radians) * side
                );
                if (collides(client, feet)) score += 2;
                if (collides(client, feet.up())) score += 3;
            }
        }
        return score;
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
        avoidanceTicks = 0;
        strafeTicks = 0;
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