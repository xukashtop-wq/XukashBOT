package top.xukash.xukashbot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.item.PickaxeItem;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.registry.Registries;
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
    private static boolean minerEnabled = false;
    private static int minerWarpTicks = 0;
    private static int minerScanTicks = 0;
    private static BlockPos minerTarget = null;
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

    private static final float MAX_TURN = 1.15F;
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
            if (minerEnabled) {
                tickMiner(client);
                return;
            }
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
                blockedTicks = 0;
                strafeTicks = 0;
            }

            // Shorter, varied travel legs: gentle heading changes every 8–15 seconds.
            if (!turning && avoidanceTicks == 0 && --decisionTicks <= 0) {
                float angle = 12.0F + RANDOM.nextFloat() * 16.0F;
                targetYaw = yaw + (RANDOM.nextBoolean() ? angle : -angle);
                turning = true;
                decisionTicks = 160 + RANDOM.nextInt(141);
                if (RANDOM.nextFloat() < 0.12F) sprintTicks = 35 + RANDOM.nextInt(65);
                if (RANDOM.nextFloat() < 0.22F) {
                    strafeLeft = RANDOM.nextBoolean();
                    strafeTicks = 18 + RANDOM.nextInt(28);
                }
            }

            if (turning) {
                float difference = wrapDegrees(targetYaw - yaw);
                // Keep moving while yaw eases toward the target: no stop-and-turn behavior.
                float turnLimit = avoidingObstacle ? 1.8F : MAX_TURN;
                float turnFactor = avoidingObstacle ? 0.14F : 0.10F;
                float minStep = avoidingObstacle ? 0.16F : 0.08F;
                float step = Math.min(turnLimit, Math.max(minStep, Math.abs(difference) * turnFactor));
                if (Math.abs(difference) <= (avoidingObstacle ? 0.35F : 0.18F)) {
                    turning = false;
                    avoidingObstacle = false;
                } else {
                    player.setYaw(yaw + Math.copySign(step, difference));
                }
            }

            client.options.forwardKey.setPressed(true);
            client.options.backKey.setPressed(false);
            client.options.leftKey.setPressed(strafeTicks > 0 && strafeLeft && avoidanceTicks == 0);
            client.options.rightKey.setPressed(strafeTicks > 0 && !strafeLeft && avoidanceTicks == 0);
            client.options.sprintKey.setPressed(sprintEnabled && client.options.forwardKey.isPressed());
            client.options.attackKey.setPressed(false);
            client.options.useKey.setPressed(false);
        });
    }


    private static void tickMiner(MinecraftClient client) {
        var player = client.player;
        if (player == null || client.world == null || client.interactionManager == null) {
            release();
            return;
        }

        // Miner mode takes exclusive control: stop wandering and sprinting.
        client.options.forwardKey.setPressed(false);
        client.options.backKey.setPressed(false);
        client.options.leftKey.setPressed(false);
        client.options.rightKey.setPressed(false);
        client.options.jumpKey.setPressed(false);
        client.options.sprintKey.setPressed(false);
        client.options.useKey.setPressed(false);

        if (minerWarpTicks > 0) {
            minerWarpTicks--;
            client.options.attackKey.setPressed(false);
            return;
        }

        int pickaxeSlot = findPickaxeSlot(player);
        if (pickaxeSlot < 0) {
            client.options.attackKey.setPressed(false);
            minerTarget = null;
            return;
        }
        player.getInventory().selectedSlot = pickaxeSlot;

        if (minerTarget != null) {
            var state = client.world.getBlockState(minerTarget);
            if (state.isAir() || !isMineableTarget(state)) {
                minerTarget = null;
                client.options.attackKey.setPressed(false);
            } else {
                Vec3d center = Vec3d.ofCenter(minerTarget);
                Vec3d eye = player.getEyePos();
                Vec3d delta = center.subtract(eye);
                double distance = delta.length();
                if (distance > 4.8) {
                    minerTarget = null;
                    client.options.attackKey.setPressed(false);
                } else {
                    float targetYaw = (float)(Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
                    float targetPitch = (float)-Math.toDegrees(Math.atan2(delta.y, Math.sqrt(delta.x * delta.x + delta.z * delta.z)));
                    player.setYaw(player.getYaw() + Math.max(-7.0F, Math.min(7.0F, wrapDegrees(targetYaw - player.getYaw()))));
                    player.setPitch(player.getPitch() + Math.max(-6.0F, Math.min(6.0F, targetPitch - player.getPitch())));
                    BlockHitResult hit = (BlockHitResult) client.world.raycast(new net.minecraft.world.RaycastContext(
                        eye, center, net.minecraft.world.RaycastContext.ShapeType.OUTLINE,
                        net.minecraft.world.RaycastContext.FluidHandling.NONE, player));
                    if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(minerTarget)) {
                        client.interactionManager.updateBlockBreakingProgress(minerTarget, hit.getSide());
                        player.swingHand(Hand.MAIN_HAND);
                        client.options.attackKey.setPressed(true);
                    } else {
                        client.options.attackKey.setPressed(false);
                    }
                    return;
                }
            }
        }

        client.options.attackKey.setPressed(false);
        if (minerScanTicks > 0) {
            minerScanTicks--;
            return;
        }
        minerScanTicks = 8;
        minerTarget = findMinerTarget(client);
    }

    private static int findPickaxeSlot(net.minecraft.entity.player.PlayerEntity player) {
        for (int i = 0; i < 9; i++) {
            if (player.getInventory().getStack(i).getItem() instanceof PickaxeItem) return i;
        }
        return -1;
    }

    private static boolean isMineableTarget(net.minecraft.block.BlockState state) {
        if (state.isAir() || state.getHardness(null, BlockPos.ORIGIN) < 0.0F) return false;
        return state.isIn(BlockTags.PICKAXE_MINEABLE);
    }

    private static BlockPos findMinerTarget(MinecraftClient client) {
        var player = client.player;
        BlockPos origin = player.getBlockPos();
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        Vec3d eye = player.getEyePos();

        for (int x = -4; x <= 4; x++) {
            for (int y = -2; y <= 2; y++) {
                for (int z = -4; z <= 4; z++) {
                    BlockPos pos = origin.add(x, y, z);
                    var state = client.world.getBlockState(pos);
                    if (!isMineableTarget(state)) continue;
                    Vec3d center = Vec3d.ofCenter(pos);
                    double distance = eye.distanceTo(center);
                    if (distance > 4.8) continue;
                    BlockHitResult hit = (BlockHitResult) client.world.raycast(new net.minecraft.world.RaycastContext(
                        eye, center, net.minecraft.world.RaycastContext.ShapeType.OUTLINE,
                        net.minecraft.world.RaycastContext.FluidHandling.NONE, player));
                    if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos)) continue;

                    String id = Registries.BLOCK.getId(state.getBlock()).getPath();
                    boolean ore = id.contains("ore") || id.contains("ancient_debris");
                    // Prefer visible ores, but deliberately include stone and other pickaxe-mineable blocks.
                    double score = distance - (ore ? 2.0 : 0.0);
                    if (score < bestScore) {
                        bestScore = score;
                        best = pos.toImmutable();
                    }
                }
            }
        }
        return best;
    }

    public static boolean minerEnabled() { return minerEnabled; }

    public static void toggleMiner() {
        minerEnabled = !minerEnabled;
        minerTarget = null;
        minerScanTicks = 0;
        release();
        if (minerEnabled) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null && client.player.networkHandler != null) {
                client.player.networkHandler.sendChatCommand("warp mine");
                minerWarpTicks = 80;
            }
        } else {
            minerWarpTicks = 0;
        }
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
        if (enabled) { minerEnabled = false; minerTarget = null; }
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