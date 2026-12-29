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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class XukashBotClient implements ClientModInitializer {
    private static KeyBinding menuKey;
    private static boolean enabled = false;
    private static boolean sprintEnabled = true;
    private static boolean pvpEnabled = false;
    private static int pvpAttackDelay = 0;
    private static int pvpJumpDelay = 0;
    private static int pvpUseDelay = 0;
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
    private static final List<BlockPos> walkPath = new ArrayList<>();
    private static int walkPathIndex = 0;
    private static int walkRepathTicks = 0;
    private static int walkStuckTicks = 0;
    private static int walkJumpTicks = 0;
    private static float walkYawVelocity = 0.0F;
    private static int walkPaceTicks = 0;

    private static final float MAX_TURN = 1.15F;

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.xukashbot.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.xukashbot.main")
        );


        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) client.setScreen(new BotScreen());


            if (client.player == null || client.world == null || client.currentScreen != null) {
                if (client.player == null || client.currentScreen != null) release();
                return;
            }
            if (pvpEnabled) { tickPvp(client); return; }
            if (enabled) tickAutonomousWalker(client); else release();
        });
    }



    private static void tickPvp(MinecraftClient client) {
        var player = client.player;
        if (player == null || client.world == null || client.interactionManager == null) { release(); return; }
        if (pvpAttackDelay > 0) pvpAttackDelay--;
        if (pvpJumpDelay > 0) pvpJumpDelay--;
        if (pvpUseDelay > 0) pvpUseDelay--;

        int food = player.getHungerManager().getFoodLevel();
        float health = player.getHealth();
        int slot = -1;
        if (health <= 8.0F) {
            slot = findHotbarItem(player, net.minecraft.item.Items.ENCHANTED_GOLDEN_APPLE);
            if (slot < 0) slot = findHotbarItem(player, net.minecraft.item.Items.GOLDEN_APPLE);
        }
        if (slot < 0 && food <= 16) slot = findFoodSlot(player);
        if (slot >= 0) {
            player.getInventory().setSelectedSlot(slot);
            setBotKey(client.options.forwardKey, false);
            setBotKey(client.options.sprintKey, false);
            setBotKey(client.options.attackKey, false);
            setBotKey(client.options.useKey, true);
            return;
        }
        if (!player.isUsingItem()) setBotKey(client.options.useKey, false);

        net.minecraft.entity.player.PlayerEntity target = null;
        double nearest = 3.8D * 3.8D;
        for (var candidate : client.world.getPlayers()) {
            if (candidate == player || !candidate.isAlive() || candidate.isSpectator()) continue;
            double distance = player.squaredDistanceTo(candidate);
            if (distance <= nearest && player.canSee(candidate)) { nearest = distance; target = candidate; }
        }
        if (target == null) {
            setBotKey(client.options.forwardKey, false);
            setBotKey(client.options.backKey, false);
            setBotKey(client.options.leftKey, false);
            setBotKey(client.options.rightKey, false);
            setBotKey(client.options.sprintKey, false);
            setBotKey(client.options.jumpKey, false);
            setBotKey(client.options.attackKey, false);
            return;
        }

        double dx = target.getX() - player.getX();
        double dy = target.getEyeY() - player.getEyeY();
        double dz = target.getZ() - player.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float wantedYaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
        float wantedPitch = (float)-Math.toDegrees(Math.atan2(dy, Math.max(0.001D, horizontal)));
        player.setYaw(player.getYaw() + clampTurn(wrapDegrees(wantedYaw - player.getYaw()), 8.0F));
        player.setPitch(player.getPitch() + clampTurn(wantedPitch - player.getPitch(), 5.0F));

        double distance = Math.sqrt(nearest);
        setBotKey(client.options.backKey, false);
        setBotKey(client.options.leftKey, false);
        setBotKey(client.options.rightKey, false);
        setBotKey(client.options.forwardKey, distance > 2.85D);
        setBotKey(client.options.sprintKey, distance > 3.25D);
        setBotKey(client.options.jumpKey, distance > 2.2D && distance < 3.6D
                && player.isOnGround() && pvpJumpDelay == 0);

        boolean criticalWindow = !player.isOnGround() && player.fallDistance > 0.0F
                && !player.isClimbing() && !player.isTouchingWater() && !player.isInLava();
        boolean inReach = player.squaredDistanceTo(target) <= 3.35D * 3.35D;
        if (inReach && pvpAttackDelay == 0
                && (criticalWindow || player.getAttackCooldownProgress(0.5F) >= 0.92F)) {
            client.interactionManager.attackEntity(player, target);
            player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
            pvpAttackDelay = criticalWindow ? 7 : 10;
            if (player.isOnGround()) pvpJumpDelay = 5;
        }
    }

    private static int findHotbarItem(net.minecraft.entity.player.PlayerEntity player, net.minecraft.item.Item item) {
        for (int i = 0; i < 9; i++) if (player.getInventory().getStack(i).isOf(item)) return i;
        return -1;
    }

    private static int findFoodSlot(net.minecraft.entity.player.PlayerEntity player) {
        for (int i = 0; i < 9; i++) {
            var stack = player.getInventory().getStack(i);
            if (stack.getItem().getFoodComponent() != null && !stack.isOf(net.minecraft.item.Items.ROTTEN_FLESH)
                    && !stack.isOf(net.minecraft.item.Items.SPIDER_EYE)
                    && !stack.isOf(net.minecraft.item.Items.POISONOUS_POTATO)) return i;
        }
        return -1;
    }

    /**
     * Local grid path planner for the autonomous walking mode.
     * It chooses a reachable waypoint, then follows it with gradual yaw changes.
     * The planner treats snow as a walkable overlay, rejects hazards and unsupported
     * ground, and permits one-block steps and climbable blocks.
     */
    private static void tickAutonomousWalker(MinecraftClient client) {
        var player = client.player;
        if (player == null || client.world == null) { release(); return; }

        if (walkJumpTicks > 0) walkJumpTicks--;

        // Keep one route for several seconds. Rebuilding a random route every few
        // ticks makes the player oscillate and spin instead of actually walking.
        if (walkPath.isEmpty() || walkPathIndex >= walkPath.size()) {
            List<BlockPos> newPath = buildWanderPath(client);
            if (newPath.isEmpty()) {
                release();
                walkStuckTicks = 0;
                return;
            }
            walkPath.clear();
            walkPath.addAll(newPath);
            walkPathIndex = 0;
            walkStuckTicks = 0;
        }

        BlockPos feet = player.getBlockPos();
        while (walkPathIndex < walkPath.size()) {
            BlockPos waypoint = walkPath.get(walkPathIndex);
            double wx = waypoint.getX() + 0.5;
            double wz = waypoint.getZ() + 0.5;
            if (Math.hypot(wx - player.getX(), wz - player.getZ()) < 0.58
                    && Math.abs(waypoint.getY() - feet.getY()) <= 1) {
                walkPathIndex++;
            } else {
                break;
            }
        }

        if (walkPathIndex >= walkPath.size()) {
            walkPath.clear();
            setBotKey(client.options.forwardKey, false);
            setBotKey(client.options.sprintKey, false);
            setBotKey(client.options.jumpKey, false);
            return;
        }

        // Aim a little farther along the route, rather than snapping the camera
        // toward every adjacent grid cell. This prevents left-right micro-corrections.
        int lookAhead = walkPathIndex;
        double previewDistance = Math.hypot(
                walkPath.get(walkPathIndex).getX() + 0.5 - player.getX(),
                walkPath.get(walkPathIndex).getZ() + 0.5 - player.getZ());
        while (lookAhead + 1 < walkPath.size() && previewDistance < 4.5) {
            BlockPos a = walkPath.get(lookAhead);
            BlockPos b = walkPath.get(lookAhead + 1);
            previewDistance += Math.hypot(b.getX() - a.getX(), b.getZ() - a.getZ());
            lookAhead++;
        }
        BlockPos target = walkPath.get(lookAhead);
        BlockPos next = walkPath.get(walkPathIndex);
        double dx = target.getX() + 0.5 - player.getX();
        double dz = target.getZ() + 0.5 - player.getZ();
        float desiredYaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
        float yawError = wrapDegrees(desiredYaw - player.getYaw());

        double moved = Math.hypot(player.getX() - lastX, player.getZ() - lastZ);
        if (moved < 0.012 && player.isOnGround() && Math.abs(yawError) < 32.0F) {
            walkStuckTicks++;
        } else {
            walkStuckTicks = 0;
        }
        lastX = player.getX();
        lastZ = player.getZ();

        // If genuinely stuck while already facing the route, discard the route
        // once; do not spin in place trying a stream of random escape angles.
        if (walkStuckTicks >= 32) {
            walkPath.clear();
            walkPathIndex = 0;
            walkStuckTicks = 0;
            setBotKey(client.options.forwardKey, false);
            setBotKey(client.options.sprintKey, false);
            setBotKey(client.options.jumpKey, false);
            return;
        }

        // Faster anticipatory steering: the route target is selected up to
        // 4.5 blocks ahead, so the bot begins turning before reaching a wall.
        float wantedYawSpeed = clampTurn(yawError * 0.30F, 7.0F);
        walkYawVelocity += clampTurn(wantedYawSpeed - walkYawVelocity, 1.15F);
        if (Math.abs(yawError) < 0.45F && Math.abs(walkYawVelocity) < 0.35F) {
            walkYawVelocity = 0.0F;
        }
        player.setYaw(player.getYaw() + walkYawVelocity);
        player.setPitch(player.getPitch() + clampTurn(-player.getPitch(), 0.25F));

        boolean climbing = player.isClimbing()
                || isClimbableAt(client, feet)
                || isClimbableAt(client, feet.up())
                || isClimbableAt(client, next)
                || isClimbableAt(client, next.up());

        boolean stepUp = next.getY() > feet.getY() && player.isOnGround();
        if (stepUp && walkJumpTicks == 0 && Math.abs(yawError) < 20.0F) {
            walkJumpTicks = 2;
        }

        // Rotate first on sharp corners, then walk forward. Never add random
        // strafing or random yaw offsets while a valid waypoint path exists.
        boolean facingRoute = Math.abs(yawError) < 78.0F;
        // If the corridor ahead is blocked and the route still points forward,
        // rebuild immediately so BFS selects a real detour around the obstacle.
        if (Math.abs(yawError) < 35.0F && isImmediateRouteBlocked(client, player.getYaw())) {
            walkPath.clear();
            walkPathIndex = 0;
            setBotKey(client.options.forwardKey, false);
            setBotKey(client.options.sprintKey, false);
            return;
        }
        // Keep moving through ordinary bends; pause only for a sharp corner.
        setBotKey(client.options.forwardKey, Math.abs(yawError) < 100.0F || climbing);
        setBotKey(client.options.backKey, false);
        setBotKey(client.options.leftKey, false);
        setBotKey(client.options.rightKey, false);
        setBotKey(client.options.jumpKey, climbing ? false : walkJumpTicks > 0);
        // Alternate longer walking and running stretches. Sprint only on a
        // clear, straight section; never toggle it every few ticks.
        walkPaceTicks++;
        boolean runPhase = (walkPaceTicks % 300) < 105;
        boolean clearRun = lookAhead > walkPathIndex && Math.abs(yawError) < 12.0F;
        setBotKey(client.options.sprintKey, sprintEnabled && runPhase && facingRoute
                && clearRun && !stepUp && !climbing);
        setBotKey(client.options.attackKey, false);
        setBotKey(client.options.useKey, false);
    }

    private static List<BlockPos> buildWanderPath(MinecraftClient client) {
        BlockPos start = client.player.getBlockPos().toImmutable();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Map<BlockPos, BlockPos> parent = new HashMap<>();
        List<BlockPos> goals = new ArrayList<>();
        queue.add(start);
        parent.put(start, start);

        while (!queue.isEmpty() && parent.size() < 1500) {
            BlockPos current = queue.removeFirst();
            int distX = current.getX() - start.getX();
            int distZ = current.getZ() - start.getZ();
            double horizontalDistance = Math.hypot(distX, distZ);
            if (horizontalDistance >= 9.0 && horizontalDistance <= 16.0) {
                goals.add(current);
            }

            for (int[] dir : WALK_DIRECTIONS) {
                for (int dy : new int[]{0, 1, -1}) {
                    BlockPos next = current.add(dir[0], dy, dir[1]).toImmutable();
                    if (parent.containsKey(next)) continue;
                    if (Math.abs(next.getX() - start.getX()) > 18
                            || Math.abs(next.getZ() - start.getZ()) > 18
                            || Math.abs(next.getY() - start.getY()) > 4) continue;
                    if (!canWalkBetween(client, current, next, dir[0], dir[1])) continue;
                    parent.put(next, current);
                    queue.addLast(next);
                }
            }

            // Vertical ladder segments are valid route nodes even without floor support.
            if (isClimbableAt(client, current) || isClimbableAt(client, current.up())) {
                for (int dy : new int[]{1, -1}) {
                    BlockPos next = current.up(dy).toImmutable();
                    if (!parent.containsKey(next) && Math.abs(next.getY() - start.getY()) <= 4
                            && isClearBodySpace(client, next)) {
                        parent.put(next, current);
                        queue.addLast(next);
                    }
                }
            }
        }

        if (goals.isEmpty()) return Collections.emptyList();

        // Prefer a long route that continues roughly in the player's current
        // heading. Randomly selecting any reachable endpoint made the bot turn
        // around at the end of nearly every short route.
        float currentYaw = client.player.getYaw();
        BlockPos goal = goals.get(0);
        double bestGoalScore = Double.MAX_VALUE;
        for (BlockPos candidate : goals) {
            double gx = candidate.getX() + 0.5 - client.player.getX();
            double gz = candidate.getZ() + 0.5 - client.player.getZ();
            float candidateYaw = (float)Math.toDegrees(Math.atan2(-gx, gz));
            double distance = Math.hypot(gx, gz);
            double score = Math.abs(wrapDegrees(candidateYaw - currentYaw))
                    + Math.abs(distance - 9.0) * 1.6;
            if (score < bestGoalScore) {
                bestGoalScore = score;
                goal = candidate;
            }
        }
        List<BlockPos> path = new ArrayList<>();
        BlockPos cursor = goal;
        while (!cursor.equals(start) && path.size() < 100) {
            path.add(cursor);
            cursor = parent.get(cursor);
            if (cursor == null) return Collections.emptyList();
        }
        Collections.reverse(path);
        return smoothWanderPath(client, path);
    }

    /**
     * Remove grid-like zigzags from the BFS route. Keep the furthest waypoint
     * that can be reached in a straight, collision-free corridor, then repeat.
     */
    private static List<BlockPos> smoothWanderPath(MinecraftClient client, List<BlockPos> raw) {
        if (raw.size() < 3) return raw;
        List<BlockPos> smooth = new ArrayList<>();
        int anchor = 0;
        while (anchor < raw.size() - 1) {
            // Always keep the fallback index inside the route. The previous
            // implementation advanced anchor to the final element and then
            // attempted raw.get(anchor + 1), crashing the client.
            int chosen = anchor + 1;
            for (int candidate = raw.size() - 1; candidate > anchor + 1; candidate--) {
                if (hasClearWalkSegment(client, raw.get(anchor), raw.get(candidate))) {
                    chosen = candidate;
                    break;
                }
            }
            if (chosen <= anchor || chosen >= raw.size()) break;
            smooth.add(raw.get(chosen));
            anchor = chosen;
        }
        return smooth;
    }

    private static boolean hasClearWalkSegment(MinecraftClient client, BlockPos from, BlockPos to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double distance = Math.hypot(dx, dz);
        int samples = Math.max(2, (int)Math.ceil(distance * 4.0));
        int previousY = from.getY();
        for (int i = 1; i <= samples; i++) {
            double t = (double)i / samples;
            int x = (int)Math.floor(from.getX() + 0.5 + dx * t);
            int z = (int)Math.floor(from.getZ() + 0.5 + dz * t);
            int expectedY = (int)Math.round(from.getY() + (to.getY() - from.getY()) * t);
            BlockPos feet = new BlockPos(x, expectedY, z);
            boolean valid = isWalkableFeet(client, feet);
            if (!valid && isWalkableFeet(client, feet.up())) {
                feet = feet.up();
                valid = true;
            }
            if (!valid || Math.abs(feet.getY() - previousY) > 1) return false;
            previousY = feet.getY();
        }
        return true;
    }

    private static final int[][] WALK_DIRECTIONS = {
        {1, 0}, {-1, 0}, {0, 1}, {0, -1},
        {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };

    private static boolean canWalkBetween(MinecraftClient client, BlockPos from, BlockPos to, int dx, int dz) {
        int dy = to.getY() - from.getY();
        if (Math.abs(dy) > 1) return false;
        if (!isWalkableFeet(client, to)) {
            boolean ladder = isClimbableAt(client, from) || isClimbableAt(client, from.up())
                    || isClimbableAt(client, to) || isClimbableAt(client, to.up());
            if (!ladder || !isClearBodySpace(client, to)) return false;
        }
        if (dx != 0 && dz != 0) {
            BlockPos sideA = from.add(dx, dy, 0);
            BlockPos sideB = from.add(0, dy, dz);
            if (!isWalkableFeet(client, sideA) || !isWalkableFeet(client, sideB)) return false;
        }
        return true;
    }

    private static boolean isWalkableFeet(MinecraftClient client, BlockPos feet) {
        if (isHazardCell(client, feet) || isHazardCell(client, feet.up())) return false;
        if (!isClearBodySpace(client, feet)) return false;
        BlockPos supportPos = groundSupportPos(client, feet.down());
        var support = client.world.getBlockState(supportPos);
        if (support.getCollisionShape(client.world, supportPos).isEmpty()) {
            return isClimbableAt(client, feet) || isClimbableAt(client, feet.up());
        }
        if (!support.getFluidState().isEmpty()) return false;
        var block = support.getBlock();
        if (block == Blocks.CACTUS || block == Blocks.MAGMA_BLOCK
                || block == Blocks.CAMPFIRE || block == Blocks.SOUL_CAMPFIRE
                || block == Blocks.FIRE || block == Blocks.SOUL_FIRE
                || block == Blocks.SWEET_BERRY_BUSH || block == Blocks.POWDER_SNOW) return false;

        // Require a solid landing surface and reject unsupported drops/void edges.
        return !isPortalNearby(client, feet, 2);
    }

    private static boolean isClearBodySpace(MinecraftClient client, BlockPos feet) {
        // Check the full two-block player height. Diagonal transitions are separately
        // checked against both side cells so narrow passages remain traversable.
        return !collides(client, feet) && !collides(client, feet.up());
    }

    private static boolean isHazardCell(MinecraftClient client, BlockPos pos) {
        var state = client.world.getBlockState(pos);
        if (state.isOf(Blocks.NETHER_PORTAL) || state.isOf(Blocks.END_PORTAL)
                || state.isOf(Blocks.END_GATEWAY) || state.isOf(Blocks.POWDER_SNOW)
                || state.isOf(Blocks.CACTUS) || state.isOf(Blocks.MAGMA_BLOCK)
                || state.isOf(Blocks.FIRE) || state.isOf(Blocks.SOUL_FIRE)
                || state.isOf(Blocks.SWEET_BERRY_BUSH)) return true;
        return !state.getFluidState().isEmpty();
    }

    private static boolean isPortalNearby(MinecraftClient client, BlockPos feet, int radius) {
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                for (int y = -1; y <= 2; y++) {
                    var state = client.world.getBlockState(feet.add(x, y, z));
                    if (state.isOf(Blocks.NETHER_PORTAL) || state.isOf(Blocks.END_PORTAL)
                            || state.isOf(Blocks.END_GATEWAY)) return true;
                }
            }
        }
        return false;
    }

    private static boolean isImmediateRouteBlocked(MinecraftClient client, float yaw) {
        var player = client.player;
        double radians = Math.toRadians(yaw);
        double dx = -Math.sin(radians), dz = Math.cos(radians);
        // Probe a full five-block corridor, including the player's shoulder width.
        for (double step : new double[]{1.0, 2.0, 3.0, 4.0, 5.0}) {
            double px = player.getX() + dx * step;
            double pz = player.getZ() + dz * step;
            BlockPos feet = BlockPos.ofFloored(px, player.getY(), pz);
            if (!isWalkableFeet(client, feet)) return true;
            double sideX = Math.cos(radians) * 0.32;
            double sideZ = Math.sin(radians) * 0.32;
            BlockPos left = BlockPos.ofFloored(px + sideX, player.getY(), pz + sideZ);
            BlockPos right = BlockPos.ofFloored(px - sideX, player.getY(), pz - sideZ);
            if (!isWalkableFeet(client, left) || !isWalkableFeet(client, right)) return true;
        }
        return false;
    }

    private static float chooseSafeEscapeYaw(MinecraftClient client, float currentYaw) {
        float bestYaw = currentYaw;
        int bestScore = Integer.MIN_VALUE;
        // Prefer a gentle left/right detour; use a wider turn only if both sides are blocked.
        for (float offset : new float[]{-25, 25, -40, 40, -60, 60, -85, 85, -120, 120, 180}) {
            float candidate = currentYaw + offset;
            int score = scoreDirection(client, client.player.getX(), client.player.getY(),
                    client.player.getZ(), candidate, currentYaw);
            score -= (int)(Math.abs(offset) * 0.12F);
            if (score > bestScore) {
                bestScore = score;
                bestYaw = candidate;
            }
        }
        return bestScore < -30 ? currentYaw + 90.0F : bestYaw;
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
            if (isHazardCell(client, centerFeet) || isHazardCell(client, centerFeet.up())
                    || isPortalNearby(client, centerFeet, 2)) return -100;
            if ((collides(client, centerFeet) && !stepUp) || collides(client, centerFeet.up())) return -100;

            BlockPos supportPos = stepUp ? centerFeet : centerFeet.down();
            supportPos = groundSupportPos(client, supportPos);
            var centerFloor = client.world.getBlockState(supportPos);
            if (centerFloor.getCollisionShape(client.world, supportPos).isEmpty()
                    || !centerFloor.getFluidState().isEmpty()
                    || isPortalNearby(client, centerFeet, 2)) {
                score -= 15;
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

    private static float clampTurn(float value, float limit) { return Math.max(-limit, Math.min(limit, value)); }

    private static float wrapDegrees(float angle) {
        angle %= 360.0F;
        if (angle >= 180.0F) angle -= 360.0F;
        if (angle < -180.0F) angle += 360.0F;
        return angle;
    }

    public static boolean enabled() { return enabled; }
    public static boolean pvpEnabled() { return pvpEnabled; }
    public static void togglePvp() {
        pvpEnabled = !pvpEnabled;
        if (pvpEnabled) { enabled = false; walkPath.clear(); walkPathIndex = 0; }
        release();
    }
    public static boolean sprintEnabled() { return sprintEnabled; }

    public static void toggleEnabled() {
        enabled = !enabled;
        if (enabled) pvpEnabled = false;
        if (!enabled) release();
        turning = false;
        avoidingObstacle = false;
        walkPath.clear();
        walkPathIndex = 0;
        walkYawVelocity = 0.0F;
        walkPaceTicks = 0;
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

    // All synthetic input goes through this single point. The release routine
    // below is the only place that restores the actual hardware state.
    private static void setBotKey(KeyBinding binding, boolean pressed) {
        binding.setPressed(pressed);
    }

    public static void release() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        // Restore the real hardware state instead of forcing every binding to
        // false. Forcing false after the tick input poll can swallow a held W,
        // Ctrl, mouse button, etc. until the physical key is released/repressed.
        restorePhysicalKeyState(client, client.options.forwardKey);
        restorePhysicalKeyState(client, client.options.backKey);
        restorePhysicalKeyState(client, client.options.leftKey);
        restorePhysicalKeyState(client, client.options.rightKey);
        restorePhysicalKeyState(client, client.options.jumpKey);
        restorePhysicalKeyState(client, client.options.sprintKey);
        restorePhysicalKeyState(client, client.options.attackKey);
        restorePhysicalKeyState(client, client.options.useKey);
    }

    private static void restorePhysicalKeyState(MinecraftClient client, KeyBinding binding) {
        long window = client.getWindow().getHandle();
        boolean physicallyDown = false;

        // Resolve the binding through the public matching API (Yarn 1.21.4
        // does not expose a getBoundKey accessor).
        for (int code = GLFW.GLFW_KEY_SPACE; code <= GLFW.GLFW_KEY_LAST; code++) {
            if (binding.matchesKey(code, 0)) {
                physicallyDown = GLFW.glfwGetKey(window, code) == GLFW.GLFW_PRESS;
                break;
            }
        }
        if (!physicallyDown) {
            for (int button = 0; button <= GLFW.GLFW_MOUSE_BUTTON_LAST; button++) {
                if (binding.matchesMouse(button)) {
                    physicallyDown = GLFW.glfwGetMouseButton(window, button) == GLFW.GLFW_PRESS;
                    break;
                }
            }
        }
        binding.setPressed(physicallyDown);
    }
}