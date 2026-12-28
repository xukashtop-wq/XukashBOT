package top.xukash.xukashbot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import org.lwjgl.glfw.GLFW;
import java.util.Random;

public class XukashBotClient implements ClientModInitializer {
    private static KeyBinding menuKey;
    private static KeyBinding greetingKey;
    private static boolean enabled = false;
    private static boolean trailFollowing = true;
    private static boolean sprintEnabled = true;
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
    private static boolean avoidingObstacle;
    private static int pathScanTicks;
    private static double lastX, lastZ;

    private static final float MAX_TURN = 0.38F;
    private static final String GREETING = "Всем привет, друзья! Я новичек на сервере";

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.xukashbot.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.xukashbot.main")
        );
        greetingKey = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.xukashbot.greeting", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_I, "category.xukashbot.main")
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) client.setScreen(new BotScreen());
            while (greetingKey.wasPressed()) {
                if (client.player != null && client.world != null && client.currentScreen == null) {
                    client.player.networkHandler.sendChatMessage(GREETING);
                }
            }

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

            // Scan the walkable corridor regularly. Prefer continuous ground matching
            // the surface under the player, and turn away before reaching obstacles.
            if (pathScanTicks > 0) pathScanTicks--;
            if (trailFollowing && pathScanTicks == 0 && !turning && avoidanceTicks == 0) {
                float bestOffset = 0.0F;
                int straightScore = scoreDirection(client, player.getX(), player.getY(), player.getZ(), yaw, yaw);
                int bestScore = straightScore;
                for (float offset : new float[]{-90, -70, -50, -35, -22, -12, 12, 22, 35, 50, 70, 90}) {
                    int score = scoreDirection(client, player.getX(), player.getY(), player.getZ(), yaw + offset, yaw)
                        - (int)(Math.abs(offset) * 0.10F);
                    if (score > bestScore) {
                        bestScore = score;
                        bestOffset = offset;
                    }
                }
                pathScanTicks = 5;
                if (bestOffset != 0.0F && (straightScore < 12 || bestScore >= straightScore + 5)) {
                    targetYaw = yaw + bestOffset;
                    turning = true;
                    avoidingObstacle = true;
                    avoidanceTicks = 24;
                    pauseTicks = 4;
                    strafeTicks = 0;
                    blockedTicks = 0;
                }
            }

            if (blockedTicks >= 12 && !turning && avoidanceTicks == 0) {
                float bestOffset = 90.0F;
                int bestScore = Integer.MIN_VALUE;
                for (float offset : new float[]{-110, -90, -70, 70, 90, 110, 150, -150}) {
                    int score = scoreDirection(client, player.getX(), player.getY(), player.getZ(), yaw + offset, yaw);
                    if (score > bestScore) {
                        bestScore = score;
                        bestOffset = offset;
                    }
                }
                targetYaw = yaw + bestOffset;
                turning = true;
                avoidingObstacle = true;
                avoidanceTicks = 30;
                pauseTicks = 8;
                blockedTicks = 0;
                strafeTicks = 0;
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
                float turnLimit = avoidingObstacle ? 4.0F : MAX_TURN;
                float turnFactor = avoidingObstacle ? 0.35F : 0.18F;
                float step = Math.min(turnLimit, Math.max(avoidingObstacle ? 1.0F : 0.18F, Math.abs(difference) * turnFactor));
                if (Math.abs(difference) <= (avoidingObstacle ? 2.0F : 0.22F)) {
                    turning = false;
                    avoidingObstacle = false;
                } else {
                    player.setYaw(yaw + Math.copySign(step, difference));
                }
            }

            client.options.forwardKey.setPressed(pauseTicks == 0 && !(avoidingObstacle && turning));
            client.options.backKey.setPressed(false);
            client.options.leftKey.setPressed(strafeTicks > 0 && strafeLeft && avoidanceTicks == 0);
            client.options.rightKey.setPressed(strafeTicks > 0 && !strafeLeft && avoidanceTicks == 0);
            client.options.sprintKey.setPressed(sprintEnabled && client.options.forwardKey.isPressed());
            client.options.attackKey.setPressed(false);
            client.options.useKey.setPressed(false);
        });
    }

    private static int scoreDirection(MinecraftClient client, double x, double y, double z, float candidateYaw, float currentYaw) {
        double radians = Math.toRadians(candidateYaw);
        double dx = -Math.sin(radians);
        double dz = Math.cos(radians);
        double sideX = Math.cos(radians);
        double sideZ = Math.sin(radians);
        BlockPos currentFloor = BlockPos.ofFloored(x, y, z).down();
        var preferredGround = groundSupportPos(client, currentFloor).equals(currentFloor)
            ? client.world.getBlockState(currentFloor).getBlock()
            : client.world.getBlockState(groundSupportPos(client, currentFloor)).getBlock();
        int score = 0;

        for (double distance : new double[]{1.0, 2.0, 3.0, 4.2, 5.2}) {
            double px = x + dx * distance;
            double pz = z + dz * distance;
            BlockPos centerFeet = BlockPos.ofFloored(px, y, pz);
            boolean stepUp = collides(client, centerFeet) && !collides(client, centerFeet.up()) && !collides(client, centerFeet.up(2));
            if ((collides(client, centerFeet) && !stepUp) || collides(client, centerFeet.up())) return -100;

            BlockPos supportPos = stepUp ? centerFeet : centerFeet.down();
            supportPos = groundSupportPos(client, supportPos);
            var centerFloor = client.world.getBlockState(supportPos);
            if (centerFloor.getCollisionShape(client.world, supportPos).isEmpty() || !centerFloor.getFluidState().isEmpty()) {
                score -= 9;
            } else {
                score += stepUp ? 2 : 5;
                if (centerFloor.getBlock() == preferredGround) score += 3;
            }

            Box corridor = new Box(px - 0.36, y, pz - 0.36, px + 0.36, y + 1.8, pz + 0.36);
            for (var entity : client.world.getOtherEntities(client.player, corridor)) {
                if (entity instanceof net.minecraft.entity.LivingEntity) { score -= 12; break; }
            }

            for (double side : new double[]{-0.28, 0.28}) {
                double sx = px + sideX * side;
                double sz = pz + sideZ * side;
                BlockPos sideFeet = BlockPos.ofFloored(sx, y, sz);
                if (collides(client, sideFeet) || collides(client, sideFeet.up())) score -= 3;
                else {
                    BlockPos sideSupport = groundSupportPos(client, sideFeet.down());
                    var sideFloor = client.world.getBlockState(sideSupport);
                    if (sideFloor.getCollisionShape(client.world, sideSupport).isEmpty()) score -= 1;
                }
            }
        }
        return score;
    }

    private static BlockPos groundSupportPos(MinecraftClient client, BlockPos pos) {
        // Snow layers are a walkable surface overlay, not a step or an obstacle.
        if (client.world.getBlockState(pos).isOf(Blocks.SNOW)) return pos.down();
        return pos;
    }

    private static boolean collides(MinecraftClient client, BlockPos pos) {
        var state = client.world.getBlockState(pos);
        if (state.isOf(Blocks.SNOW)) return false;
        return !state.getCollisionShape(client.world, pos).isEmpty();
    }

    private static float wrapDegrees(float angle) {
        angle %= 360.0F;
        if (angle >= 180.0F) angle -= 360.0F;
        if (angle < -180.0F) angle += 360.0F;
        return angle;
    }

    public static boolean enabled() { return enabled; }
    public static boolean trailFollowing() { return trailFollowing; }
    public static boolean sprintEnabled() { return sprintEnabled; }
    public static void toggleTrailFollowing() { trailFollowing = !trailFollowing; pathScanTicks = 0; }
    public static void toggleSprint() { sprintEnabled = !sprintEnabled; }

    public static void toggleEnabled() {
        enabled = !enabled;
        if (!enabled) release();
        turning = false;
        avoidingObstacle = false;
        pathScanTicks = 0;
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