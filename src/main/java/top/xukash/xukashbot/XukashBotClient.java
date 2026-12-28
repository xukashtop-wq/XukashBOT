package top.xukash.xukashbot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    private static BlockPos minerBreakingTarget = null;
    private static BlockPos minerCenter = null;
    private static String minerStatus = "ОЖИДАНИЕ";
    private static final int MINER_RADIUS = 12;
    // Mine cuboid shifted one block upward: X 36..60, Y 88..105, Z -42..-20.
    private static final int MINE_MIN_X = 36, MINE_MAX_X = 60;
    private static final int MINE_MIN_Y = 88, MINE_MAX_Y = 105;
    private static final int MINE_MIN_Z = -42, MINE_MAX_Z = -20;
    private static int minerEmptyTicks = 0;
    private static int minerRegenSeconds = -1;
    private static int minerTimerScanTicks = 0;
    private static int minerSwingTicks = 0;
    private static int minerWarpCooldownTicks = 0;
    private static final Pattern MINUTES_PATTERN = Pattern.compile("(\\d+)\\s*(?:мин|мину|минут)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SECONDS_PATTERN = Pattern.compile("(\\d+)\\s*(?:сек|секунд)", Pattern.CASE_INSENSITIVE);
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
    private static final String GREETING = "! Всем привет, я новичок на сервере";

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.xukashbot.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.xukashbot.main")
        );
        greetingKey = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.xukashbot.greeting", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_A, "category.xukashbot.main")
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) client.setScreen(new BotScreen());
            while (greetingKey.wasPressed()) {
                if (client.player != null && client.world != null && client.currentScreen == null) {
                    client.player.networkHandler.sendChatMessage(GREETING);
                }
            }

            if ((!enabled && !minerEnabled) || client.player == null || client.world == null || client.currentScreen != null) {
                if ((!enabled && !minerEnabled) || client.player == null || client.currentScreen != null) release();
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
            boolean ladderAhead = hasClimbableInFront(client, player.getBlockPos(), yaw);
            boolean upperBlocked = collides(client, upper);
            boolean floorSafe = !client.world.getBlockState(floor).getCollisionShape(client.world, floor).isEmpty();
            boolean oneBlockStep = feetBlocked && !headBlocked && !upperBlocked && floorSafe;

            double moved = Math.hypot(player.getX() - lastX, player.getZ() - lastZ);
            if (moved < 0.012 && player.isOnGround()) blockedTicks++;
            else blockedTicks = 0;
            lastX = player.getX();
            lastZ = player.getZ();

            // Minimal jump tap for a one-block step.
            if (player.isOnGround() && jumpCooldown == 0 && !ladderAhead &&
                (oneBlockStep || (blockedTicks >= 5 && feetBlocked && !headBlocked && !upperBlocked))) {
                jumpHoldTicks = 1;
                jumpCooldown = 12;
                blockedTicks = 0;
            }
            if (ladderAhead || player.isClimbing()) {
                jumpHoldTicks = 0;
                client.options.jumpKey.setPressed(false);
            } else {
                client.options.jumpKey.setPressed(jumpHoldTicks > 0);
            }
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
        client.options.backKey.setPressed(false);
        client.options.leftKey.setPressed(false);
        client.options.rightKey.setPressed(false);
        client.options.useKey.setPressed(false);

        if (minerWarpCooldownTicks > 0) minerWarpCooldownTicks--;
        if (minerTimerScanTicks-- <= 0) {
            minerRegenSeconds = readMineRegenerationSeconds(client);
            minerTimerScanTicks = 20;
        }

        if (minerWarpTicks > 0) {
            minerWarpTicks--;
            client.options.forwardKey.setPressed(false);
            client.options.sprintKey.setPressed(false);
            client.options.attackKey.setPressed(false);
            if (minerWarpTicks == 0) {
                minerCenter = player.getBlockPos().toImmutable();
                minerTarget = null;
                minerScanTicks = 10;
                minerEmptyTicks = 0;
                minerWarpCooldownTicks = 200;
            }
            return;
        }
        if (minerCenter == null) {
            minerCenter = player.getBlockPos().toImmutable();
        }

        int pickaxeSlot = findPickaxeSlot(player);
        if (pickaxeSlot < 0) {
            minerStatus = "НЕТ КИРКИ В ПАНЕЛИ";
            client.options.forwardKey.setPressed(false);
            client.options.sprintKey.setPressed(false);
            client.options.attackKey.setPressed(false);
            minerTarget = null;
            return;
        }
        player.getInventory().selectedSlot = pickaxeSlot;

        boolean climbingAhead = hasClimbableInFront(client, player.getBlockPos(), player.getYaw());
        if (climbingAhead || player.isClimbing()) {
            minerStatus = "ПОДЪЁМ";
            client.options.forwardKey.setPressed(true);
            client.options.sprintKey.setPressed(false);
            client.options.jumpKey.setPressed(false);
            client.options.attackKey.setPressed(false);
            return;
        }

        if (minerTarget != null) {
            var state = client.world.getBlockState(minerTarget);
            BlockPos above = minerTarget.up();
            if (state.isAir() || !isMineableTarget(state)) {
                stopMinerBreaking(client);
                minerTarget = null;
                client.options.attackKey.setPressed(false);
            } else {
                double dx = minerTarget.getX() + 0.5 - player.getX();
                double dz = minerTarget.getZ() + 0.5 - player.getZ();
                double horizontal = Math.hypot(dx, dz);
                double distance = player.getEyePos().distanceTo(Vec3d.ofCenter(minerTarget));
                if (distance > 4.25 || horizontal > 3.85) {
                    stopMinerBreaking(client);
                    minerStatus = "ИДУ К БЛОКУ " + Registries.BLOCK.getId(state.getBlock()).getPath();
                    client.options.attackKey.setPressed(false);
                    steerMinerToward(client, minerTarget);
                    return;
                }

                client.options.forwardKey.setPressed(false);
                client.options.sprintKey.setPressed(false);
                float wantedYaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
                float wantedPitch = (float)-Math.toDegrees(Math.atan2(
                    minerTarget.getY() + 0.5 - player.getEyeY(), Math.max(0.001, horizontal)));
                // Smooth, incremental look control. Keep the chosen target locked instead of
                // oscillating between nearby blocks while the player is lining up.
                float yawError = wrapDegrees(wantedYaw - player.getYaw());
                float pitchError = wantedPitch - player.getPitch();
                player.setYaw(player.getYaw() + clampTurn(yawError, 1.15F));
                player.setPitch(player.getPitch() + clampTurn(pitchError, 0.9F));

                BlockHitResult hit = raycastMinerTarget(client, minerTarget);
                boolean aimReady = Math.abs(yawError) < 3.0F && Math.abs(pitchError) < 3.0F;
                if (hit != null && aimReady) {
                    minerStatus = "ДОБЫВАЮ " + Registries.BLOCK.getId(state.getBlock()).getPath();
                    if (!minerTarget.equals(minerBreakingTarget)) {
                        stopMinerBreaking(client);
                        client.interactionManager.attackBlock(minerTarget, hit.getSide());
                        minerBreakingTarget = minerTarget.toImmutable();
                    }
                    client.interactionManager.updateBlockBreakingProgress(minerTarget, hit.getSide());
                    if (minerSwingTicks-- <= 0) {
                        player.swingHand(Hand.MAIN_HAND);
                        minerSwingTicks = 6 + RANDOM.nextInt(3);
                    }
                    client.options.attackKey.setPressed(false);
                } else if (hit != null) {
                    // Continue settling the view smoothly before starting the break animation.
                    client.options.attackKey.setPressed(false);
                    minerStatus = "НАВОДКА НА БЛОК";
                } else {
                    stopMinerBreaking(client);
                    client.options.attackKey.setPressed(false);
                    minerTarget = null;
                    minerScanTicks = 5;
                }
                return;
            }
        }

        client.options.forwardKey.setPressed(false);
        client.options.sprintKey.setPressed(false);
        client.options.attackKey.setPressed(false);
        if (minerScanTicks > 0) {
            minerScanTicks--;
            return;
        }
        minerScanTicks = 10;
        minerTarget = findMinerTarget(client);
        if (minerTarget == null) {
            minerStatus = "ИЩУ РЕСУРСЫ И ПРОКЛАДЫВАЮ ПУТЬ";
            minerEmptyTicks++;
            boolean regenerationFinished = minerRegenSeconds == 0 || (minerRegenSeconds < 0 && minerEmptyTicks >= 1100);
            if (regenerationFinished && minerWarpCooldownTicks == 0) {
                client.options.forwardKey.setPressed(false);
                client.options.sprintKey.setPressed(false);
                client.options.attackKey.setPressed(false);
                client.player.networkHandler.sendChatCommand("warp mine");
                minerWarpTicks = 80;
                minerWarpCooldownTicks = 200;
                minerCenter = null;
                minerEmptyTicks = 0;
            }
        } else {
            minerStatus = "МАРШРУТ К РЕСУРСУ";
            minerEmptyTicks = 0;
        }
    }

    public static String minerStatus() { return minerStatus; }

    private static void stopMinerBreaking(MinecraftClient client) {
        if (client.interactionManager != null && minerBreakingTarget != null) {
            client.interactionManager.cancelBlockBreaking();
        }
        minerBreakingTarget = null;
    }

    private static float clampTurn(float value, float max) {
        return Math.max(-max, Math.min(max, value));
    }

    private static void steerMinerToward(MinecraftClient client, BlockPos target) {
        var player = client.player;
        double dx = target.getX() + 0.5 - player.getX();
        double dz = target.getZ() + 0.5 - player.getZ();
        float desired = (float)Math.toDegrees(Math.atan2(-dx, dz));
        float current = player.getYaw();
        float difference = wrapDegrees(desired - current);
        float chosenOffset = 0.0F;
        int bestScore = Integer.MIN_VALUE;

        for (float offset : new float[]{0, -15, 15, -30, 30, -45, 45, -60, 60, -90, 90}) {
            float candidate = current + clampTurn(difference, 70.0F) + offset;
            int score = minerPathScore(client, candidate, desired) - (int)(Math.abs(offset) * 0.18F);
            if (score > bestScore) {
                bestScore = score;
                chosenOffset = offset;
            }
        }
        if (bestScore < -50) {
            client.options.forwardKey.setPressed(false);
            client.options.sprintKey.setPressed(false);
            minerTarget = null;
            minerScanTicks = 12;
            return;
        }

        float steerYaw = current + clampTurn(difference, 70.0F) + chosenOffset;
        player.setYaw(current + clampTurn(wrapDegrees(steerYaw - current), 1.15F));
        player.setPitch(player.getPitch() + clampTurn(-player.getPitch(), 0.8F));
        client.options.forwardKey.setPressed(true);
        client.options.sprintKey.setPressed(sprintEnabled && Math.hypot(dx, dz) > 9.0 && bestScore > 0);
    }

    private static int minerPathScore(MinecraftClient client, float yaw, float desiredYaw) {
        var player = client.player;
        double radians = Math.toRadians(yaw);
        double dx = -Math.sin(radians);
        double dz = Math.cos(radians);
        int score = 0;
        for (double step : new double[]{0.8, 1.5, 2.3}) {
            double px = player.getX() + dx * step;
            double pz = player.getZ() + dz * step;
            // Approach may begin outside the mine; target selection stays inside the cuboid.
            BlockPos feet = BlockPos.ofFloored(px, player.getY(), pz);
            if (isClimbableAt(client, feet) || isClimbableAt(client, feet.up())) {
                score += 7;
                continue;
            }
            if (collides(client, feet) || collides(client, feet.up())) return -100;
            BlockPos support = groundSupportPos(client, feet.down());
            var floor = client.world.getBlockState(support);
            if (floor.getCollisionShape(client.world, support).isEmpty() || !floor.getFluidState().isEmpty()) return -100;
            score += 10;
        }
        score -= (int)(Math.abs(wrapDegrees(desiredYaw - yaw)) * 0.08F);
        return score;
    }

    private static BlockHitResult raycastMinerTarget(MinecraftClient client, BlockPos target) {
        Vec3d eye = client.player.getEyePos();
        Vec3d top = new Vec3d(target.getX() + 0.5, target.getY() + 0.98, target.getZ() + 0.5);
        var result = client.world.raycast(new net.minecraft.world.RaycastContext(
            eye, top, net.minecraft.world.RaycastContext.ShapeType.OUTLINE,
            net.minecraft.world.RaycastContext.FluidHandling.NONE, client.player));
        if (result.getType() == HitResult.Type.BLOCK && ((BlockHitResult)result).getBlockPos().equals(target)) {
            return (BlockHitResult)result;
        }
        Vec3d center = Vec3d.ofCenter(target);
        result = client.world.raycast(new net.minecraft.world.RaycastContext(
            eye, center, net.minecraft.world.RaycastContext.ShapeType.OUTLINE,
            net.minecraft.world.RaycastContext.FluidHandling.NONE, client.player));
        if (result.getType() == HitResult.Type.BLOCK && ((BlockHitResult)result).getBlockPos().equals(target)) {
            return (BlockHitResult)result;
        }
        return null;
    }


    private static int readMineRegenerationSeconds(MinecraftClient client) {
        if (client.world == null || client.player == null) return -1;
        StringBuilder text = new StringBuilder();
        Box scan = client.player.getBoundingBox().expand(40.0, 24.0, 40.0);
        for (Entity entity : client.world.getEntitiesByClass(Entity.class, scan, e -> true)) {
            String name = entity.getName().getString();
            if (name != null) text.append(' ').append(name);
            if (entity.hasCustomName() && entity.getCustomName() != null) {
                text.append(' ').append(entity.getCustomName().getString());
            }
            if (entity instanceof DisplayEntity.TextDisplayEntity display) {
                text.append(' ').append(display.getText().getString());
            }
        }
        String value = text.toString().toLowerCase(java.util.Locale.ROOT);
        if (!value.contains("регенерац")) return -1;
        Matcher min = MINUTES_PATTERN.matcher(value);
        Matcher sec = SECONDS_PATTERN.matcher(value);
        int minutes = 0;
        int seconds = 0;
        boolean found = false;
        if (min.find()) { minutes = Integer.parseInt(min.group(1)); found = true; }
        if (sec.find()) { seconds = Integer.parseInt(sec.group(1)); found = true; }
        if (!found) {
            if (value.matches("(?s).*регенерац.*(?:готов|заверш|сейчас|0).*")) return 0;
            return -1;
        }
        return minutes * 60 + seconds;
    }

    private static int findPickaxeSlot(net.minecraft.entity.player.PlayerEntity player) {
        for (int i = 0; i < 9; i++) {
            if (player.getInventory().getStack(i).getItem() instanceof PickaxeItem) return i;
        }
        return -1;
    }

    private static boolean isMineableTarget(net.minecraft.block.BlockState state) {
        if (state.isAir()) return false;
        String id = Registries.BLOCK.getId(state.getBlock()).getPath().toLowerCase(java.util.Locale.ROOT);

        // Whitelist by registry ID, not BlockTags: server resource packs and
        // custom ore blocks often do not carry vanilla PICKAXE_MINEABLE tags.
        if (id.contains("ore") || id.equals("ancient_debris")) return true;
        return id.equals("stone") || id.equals("deepslate") || id.equals("cobblestone")
            || id.equals("cobbled_deepslate") || id.equals("granite") || id.equals("diorite")
            || id.equals("andesite") || id.equals("tuff") || id.equals("calcite")
            || id.equals("dripstone_block") || id.equals("blackstone") || id.equals("basalt")
            || id.equals("netherrack") || id.equals("end_stone") || id.equals("smooth_basalt");
    }

    private static BlockPos findMinerTarget(MinecraftClient client) {
        var player = client.player;
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;

        // Scan only the exact mine cuboid supplied by the user.
        for (int x = MINE_MIN_X; x <= MINE_MAX_X; x++) {
            for (int z = MINE_MIN_Z; z <= MINE_MAX_Z; z++) {
                for (int y = MINE_MIN_Y; y <= MINE_MAX_Y; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    var state = client.world.getBlockState(pos);
                    if (!isMineableTarget(state)) continue;

                    // Only choose blocks with at least one exposed face.
                    boolean exposed =
                        client.world.getBlockState(pos.up()).getCollisionShape(client.world, pos.up()).isEmpty()
                        || client.world.getBlockState(pos.down()).getCollisionShape(client.world, pos.down()).isEmpty()
                        || client.world.getBlockState(pos.north()).getCollisionShape(client.world, pos.north()).isEmpty()
                        || client.world.getBlockState(pos.south()).getCollisionShape(client.world, pos.south()).isEmpty()
                        || client.world.getBlockState(pos.east()).getCollisionShape(client.world, pos.east()).isEmpty()
                        || client.world.getBlockState(pos.west()).getCollisionShape(client.world, pos.west()).isEmpty();
                    if (!exposed) continue;

                    double dx = pos.getX() + 0.5 - player.getX();
                    double dy = pos.getY() + 0.5 - player.getEyeY();
                    double dz = pos.getZ() + 0.5 - player.getZ();
                    double horizontal = Math.hypot(dx, dz);
                    double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (distance < 1.5) continue;

                    String id = Registries.BLOCK.getId(state.getBlock()).getPath().toLowerCase(java.util.Locale.ROOT);
                    boolean ore = id.contains("ore") || id.equals("ancient_debris");
                    double score = distance - (ore ? 4.0 : 0.0);

                    if (raycastMinerTarget(client, pos) == null) score += 1.5;
                    if (horizontal > 4.0) {
                        float direction = (float)Math.toDegrees(Math.atan2(-dx, dz));
                        if (minerPathScore(client, direction, direction) < 0) score += 50.0;
                    }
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
        stopMinerBreaking(MinecraftClient.getInstance());
        minerCenter = null;
        minerScanTicks = 0;
        minerSwingTicks = 0;
        minerEmptyTicks = 0;
        minerRegenSeconds = -1;
        minerTimerScanTicks = 0;
        minerWarpCooldownTicks = 0;
        release();
        if (minerEnabled) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null && client.player.networkHandler != null) {
                client.player.networkHandler.sendChatCommand("warp mine");
                minerWarpTicks = 80;
            }
        } else {
            minerWarpTicks = 0;
            minerCenter = null;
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
            boolean climbable = isClimbableAt(client, centerFeet) || isClimbableAt(client, centerFeet.up());
            boolean stepUp = collides(client, centerFeet) && !climbable && !collides(client, centerFeet.up()) && !collides(client, centerFeet.up(2));
            if (climbable) {
                score += 8;
                continue;
            }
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


    private static boolean hasClimbableInFront(MinecraftClient client, BlockPos origin, float yaw) {
        double radians = Math.toRadians(yaw);
        int dx = (int)Math.round(-Math.sin(radians));
        int dz = (int)Math.round(Math.cos(radians));
        if (dx == 0 && dz == 0) return false;
        for (int forward = 1; forward <= 2; forward++) {
            BlockPos base = origin.add(dx * forward, 0, dz * forward);
            for (int dy = -1; dy <= 2; dy++) {
                if (isClimbableAt(client, base.up(dy))) return true;
            }
        }
        return false;
    }

    private static boolean isClimbableAt(MinecraftClient client, BlockPos pos) {
        var state = client.world.getBlockState(pos);
        return state.isIn(BlockTags.CLIMBABLE)
            || state.isOf(Blocks.LADDER)
            || state.isOf(Blocks.VINE)
            || state.isOf(Blocks.SCAFFOLDING);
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