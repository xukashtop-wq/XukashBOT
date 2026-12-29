package top.xukash.xukashbot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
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
    private static final int MINE_MIN_Y = 87, MINE_MAX_Y = 104;
    private static final int MINE_MIN_Z = -42, MINE_MAX_Z = -20;
    private static int minerEmptyTicks = 0;
    private static int minerRegenSeconds = -1;
    private static int minerTimerScanTicks = 0;
    private static int minerSwingTicks = 0;
    private static int minerWarpCooldownTicks = 0;
    private static final Pattern MINUTES_PATTERN = Pattern.compile("(\\d+)\\s*(?:мин|мину|минут)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SECONDS_PATTERN = Pattern.compile("(\\d+)\\s*(?:сек|секунд)", Pattern.CASE_INSENSITIVE);
    private static final Random RANDOM = new Random();


    private static int pvpAttackDelay = 0;
    private static int pvpJumpDelay = 0;
    private static int pvpUseDelay = 0;
    // PvP styles: 0 = criticals, 1 = combo, 2 = critical-combo.
    private static int pvpMode = 2;
    private static float pvpYawVelocity = 0.0F;
    private static float pvpPitchVelocity = 0.0F;
    private static int pvpRetreatTicks = 0;
    private static int pvpComboStep = 0;
    private static int pvpStrafeTicks = 0;
    private static boolean pvpStrafeLeft = true;
    private static boolean pvpPrePotionPending = false;
    private static int pvpPrePotionTicks = 0;
    private static int pvpPotionSlot = -1;
    private static boolean pvpPreSplashPending = false;
    private static int pvpPreSplashTicks = 0;
    private static boolean pvpRetreatLocked = false;
    private static int pvpSwordSlot = -1;
    private static int pvpPearlTicks = 0;
    private static int pvpPearlCooldown = 0;
    private static int pvpChasePearlTicks = 0;
    private static int pvpChasePearlCooldown = 0;
    private static int pvpTrackedTargetId = -1;
    private static double pvpLastTargetX, pvpLastTargetY, pvpLastTargetZ;
    private static boolean pvpHasLastTargetPosition = false;
    private static boolean pvpEating = false;
    private static boolean pvpEatStarted = false;
    private static int pvpEatingSlot = -1;
    private static int pvpObservedPearlId = -1;
    private static boolean pvpKnockbackEatPending = false;
    private static int pvpKnockbackCooldown = 0;
    private static boolean pvpLowHealthRecovery = false;
    private static boolean pvpLowHealthTriggered = false;
    private static boolean pvpLowHealthPearlThrown = false;
    private static final List<BlockPos> pvpPath = new ArrayList<>();
    private static int pvpPathIndex = 0;
    private static int pvpPathScanTicks = 0;
    private static int pvpPathTargetId = -1;

    private static float minerYawVelocity = 0.0F;
    private static float minerPitchVelocity = 0.0F;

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
            if (minerEnabled) { tickMiner(client); return; }
            if (enabled) tickAutonomousWalker(client); else release();
        });
    }



    private static void tickMiner(MinecraftClient client) {
        var player = client.player;
        if (player == null || client.world == null || client.interactionManager == null) {
            release();
            return;
        }
        // Collect dropped blocks before choosing another mining target.
        net.minecraft.entity.ItemEntity nearestDrop = null;
        double nearestDropDistance = 2.8;
        Box pickupArea = player.getBoundingBox().expand(3.0, 1.8, 3.0);
        for (net.minecraft.entity.ItemEntity drop : client.world.getEntitiesByClass(
                net.minecraft.entity.ItemEntity.class, pickupArea,
                item -> !item.getStack().isEmpty() && item.isAlive())) {
            double d = player.squaredDistanceTo(drop);
            if (d < nearestDropDistance * nearestDropDistance) {
                nearestDropDistance = Math.sqrt(d);
                nearestDrop = drop;
            }
        }
        if (nearestDrop != null) {
            stopMinerBreaking(client);
            minerTarget = null;
            double dxDrop = nearestDrop.getX() - player.getX();
            double dzDrop = nearestDrop.getZ() - player.getZ();
            float dropYaw = (float)Math.toDegrees(Math.atan2(-dxDrop, dzDrop));
            float dropError = wrapDegrees(dropYaw - player.getYaw());
            player.setYaw(player.getYaw() + clampTurn(dropError, 5.0F));
            player.setPitch(player.getPitch() + clampTurn(-player.getPitch(), 0.35F));
            boolean closeEnough = nearestDropDistance <= 1.15;
            setBotKey(client.options.forwardKey, !closeEnough && Math.abs(dropError) < 55.0F);
            setBotKey(client.options.sprintKey, false);
            setBotKey(client.options.jumpKey, false);
            minerStatus = closeEnough ? "ПОДБИРАЮ РЕСУРСЫ" : "ИДУ ЗА РЕСУРСАМИ";
            return;
        }

        setBotKey(client.options.backKey, false);
        setBotKey(client.options.leftKey, false);
        setBotKey(client.options.rightKey, false);
        setBotKey(client.options.useKey, false);

        if (minerWarpCooldownTicks > 0) minerWarpCooldownTicks--;
        if (minerTimerScanTicks-- <= 0) {
            minerRegenSeconds = readMineRegenerationSeconds(client);
            minerTimerScanTicks = 20;
        }

        if (minerWarpTicks > 0) {
            minerWarpTicks--;
            setBotKey(client.options.forwardKey, false);
            setBotKey(client.options.sprintKey, false);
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

        boolean inventoryFull = true;
        for (var stack : player.getInventory().main) {
            if (stack.isEmpty()) { inventoryFull = false; break; }
        }
        if (inventoryFull) {
            stopMinerBreaking(client);
            minerTarget = null;
            minerStatus = "ИНВЕНТАРЬ ЗАПОЛНЕН";
            setBotKey(client.options.forwardKey, false);
            setBotKey(client.options.sprintKey, false);
                setBotKey(client.options.jumpKey, false);
            return;
        }

        int pickaxeSlot = findPickaxeSlot(player);
        if (pickaxeSlot < 0) {
            minerStatus = "НЕТ КИРКИ В ПАНЕЛИ";
            setBotKey(client.options.forwardKey, false);
            setBotKey(client.options.sprintKey, false);
                minerTarget = null;
            return;
        }
        player.getInventory().selectedSlot = pickaxeSlot;

        boolean climbingAhead = hasClimbableInFront(client, player.getBlockPos(), player.getYaw());
        if (climbingAhead || player.isClimbing()) {
            minerStatus = "ПОДЪЁМ";
            setBotKey(client.options.forwardKey, true);
            setBotKey(client.options.sprintKey, false);
            setBotKey(client.options.jumpKey, false);
                return;
        }

        if (minerTarget != null) {
            var state = client.world.getBlockState(minerTarget);
            BlockPos above = minerTarget.up();
            if (state.isAir() || !isMineableTarget(state)) {
                stopMinerBreaking(client);
                minerTarget = null;
                minerScanTicks = 2;
                    } else {
                double dx = minerTarget.getX() + 0.5 - player.getX();
                double dz = minerTarget.getZ() + 0.5 - player.getZ();
                double horizontal = Math.hypot(dx, dz);
                double distance = player.getEyePos().distanceTo(Vec3d.ofCenter(minerTarget));
                if (distance > 4.25 || horizontal > 3.85) {
                    stopMinerBreaking(client);
                    minerStatus = "ИДУ К БЛОКУ " + Registries.BLOCK.getId(state.getBlock()).getPath();
                                steerMinerToward(client, minerTarget);
                    return;
                }

                setBotKey(client.options.forwardKey, false);
                setBotKey(client.options.sprintKey, false);
                float wantedYaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
                float wantedPitch = (float)-Math.toDegrees(Math.atan2(
                    minerTarget.getY() + 0.5 - player.getEyeY(), Math.max(0.001, horizontal)));
                // Smooth, incremental look control. Keep the chosen target locked instead of
                // oscillating between nearby blocks while the player is lining up.
                float yawError = wrapDegrees(wantedYaw - player.getYaw());
                float pitchError = wantedPitch - player.getPitch();

                // Smooth angular acceleration for mining aim, with a lower
                // terminal speed so the crosshair settles instead of snapping.
                float desiredYawSpeed = clampTurn(yawError * 0.24F, 5.0F);
                minerYawVelocity += clampTurn(desiredYawSpeed - minerYawVelocity, 0.65F);
                float desiredPitchSpeed = clampTurn(pitchError * 0.18F, 2.0F);
                minerPitchVelocity += clampTurn(desiredPitchSpeed - minerPitchVelocity, 0.24F);
                if (Math.abs(yawError) < 0.25F && Math.abs(minerYawVelocity) < 0.22F) minerYawVelocity = 0.0F;
                if (Math.abs(pitchError) < 0.25F && Math.abs(minerPitchVelocity) < 0.20F) minerPitchVelocity = 0.0F;
                player.setYaw(player.getYaw() + minerYawVelocity);
                player.setPitch(player.getPitch() + minerPitchVelocity);

                BlockHitResult hit = raycastMinerTarget(client, minerTarget);
                boolean aimReady = Math.abs(yawError) < 2.0F && Math.abs(pitchError) < 2.0F;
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
                        minerSwingTicks = 5;
                    }
                            } else if (hit != null) {
                    // Continue settling the view smoothly before starting the break animation.
                                minerStatus = "НАВОДКА НА БЛОК";
                } else {
                    stopMinerBreaking(client);
                                minerTarget = null;
                    minerScanTicks = 5;
                }
                return;
            }
        }

        setBotKey(client.options.forwardKey, false);
        setBotKey(client.options.sprintKey, false);
        if (minerScanTicks > 0) {
            minerScanTicks--;
            return;
        }
        minerScanTicks = 8;
        minerTarget = findMinerTarget(client);
        if (minerTarget == null) {
            minerStatus = "ИЩУ РЕСУРСЫ И ПРОКЛАДЫВАЮ ПУТЬ";
            minerEmptyTicks++;
            boolean regenerationFinished = minerRegenSeconds == 0 || (minerRegenSeconds < 0 && minerEmptyTicks >= 1100);
            if (regenerationFinished && minerWarpCooldownTicks == 0) {
                setBotKey(client.options.forwardKey, false);
                setBotKey(client.options.sprintKey, false);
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


    private static void tickPvp(MinecraftClient client) {
        var player = client.player;
        if (player == null || client.world == null || client.interactionManager == null) { release(); return; }
        if (pvpSwordSlot < 0) pvpSwordSlot = findSwordSlot(player);

        if (pvpAttackDelay > 0) pvpAttackDelay--;
        if (pvpJumpDelay > 0) pvpJumpDelay--;
        if (pvpPearlCooldown > 0) pvpPearlCooldown--;
        if (pvpChasePearlCooldown > 0) pvpChasePearlCooldown--;
        if (pvpKnockbackCooldown > 0) pvpKnockbackCooldown--;
        if (pvpChasePearlTicks > 0) {
            pvpChasePearlTicks--;
            setBotKey(client.options.useKey, pvpChasePearlTicks > 0);
            if (pvpChasePearlTicks == 0) {
                setBotKey(client.options.useKey, false);
                if (pvpKnockbackEatPending) {
                    int appleSlot = findHotbarItem(player, net.minecraft.item.Items.ENCHANTED_GOLDEN_APPLE);
                    if (appleSlot < 0) appleSlot = findHotbarItem(player, net.minecraft.item.Items.GOLDEN_APPLE);
                    if (appleSlot >= 0) {
                        player.getInventory().setSelectedSlot(appleSlot);
                        pvpEating = true;
                        pvpEatStarted = false;
                        pvpEatingSlot = appleSlot;
                    } else if (pvpSwordSlot >= 0) {
                        player.getInventory().setSelectedSlot(pvpSwordSlot);
                    }
                    pvpKnockbackEatPending = false;
                } else if (pvpSwordSlot >= 0) {
                    player.getInventory().setSelectedSlot(pvpSwordSlot);
                }
            }
        }
        if (pvpRetreatLocked && player.getHealth() >= 12.0F) pvpRetreatLocked = false;

        float health = player.getHealth();
        int food = player.getHungerManager().getFoodLevel();
        if (health >= 5.0F) pvpLowHealthTriggered = false;
        if (health < 5.0F && !pvpLowHealthTriggered) {
            pvpLowHealthTriggered = true;
            pvpLowHealthRecovery = true;
            pvpLowHealthPearlThrown = false;
            pvpEating = false;
            pvpEatStarted = false;
            pvpEatingSlot = -1;
        }

        // Before the first engagement, drink a regular (drinkable) potion from the hotbar.
        if (pvpPrePotionPending) {
            if (pvpPotionSlot < 0) pvpPotionSlot = findHotbarItem(player, net.minecraft.item.Items.POTION);
            if (pvpPotionSlot >= 0) {
                if (pvpPrePotionTicks == 0) {
                    player.getInventory().setSelectedSlot(pvpPotionSlot);
                    pvpPrePotionTicks = 38;
                }
                setBotKey(client.options.useKey, true);
                setBotKey(client.options.attackKey, false);
                setBotKey(client.options.forwardKey, false);
                setBotKey(client.options.backKey, false);
                setBotKey(client.options.leftKey, false);
                setBotKey(client.options.rightKey, false);
                setBotKey(client.options.sprintKey, false);
                setBotKey(client.options.jumpKey, false);
                if (--pvpPrePotionTicks <= 0 || (pvpPrePotionTicks < 30 && !player.isUsingItem())) {
                    setBotKey(client.options.useKey, false);
                    pvpSwordSlot = findSwordSlot(player);
                    if (pvpSwordSlot >= 0) player.getInventory().setSelectedSlot(pvpSwordSlot);
                    pvpPrePotionPending = false;
                    pvpPotionSlot = -1;
                }
                return;
            }
            pvpPrePotionPending = false;
        }

        // Throw a splash buff potion at the bot's feet before entering combat.
        if (pvpPreSplashPending) {
            int splashSlot = findHotbarItem(player, net.minecraft.item.Items.SPLASH_POTION);
            if (splashSlot >= 0) {
                if (pvpPreSplashTicks == 0) {
                    player.getInventory().setSelectedSlot(splashSlot);
                    player.setPitch(80.0F);
                    setBotKey(client.options.useKey, true);
                    pvpPreSplashTicks = 1;
                } else {
                    setBotKey(client.options.useKey, false);
                    pvpPreSplashPending = false;
                    pvpPreSplashTicks = 0;
                    if (pvpSwordSlot >= 0) player.getInventory().setSelectedSlot(pvpSwordSlot);
                }
                return;
            }
            pvpPreSplashPending = false;
        }

        // Find the nearest visible opponent within the configured 20-block detection radius.
        net.minecraft.entity.player.PlayerEntity target = null;
        double nearestSq = 40.0D * 40.0D;
        for (var candidate : client.world.getPlayers()) {
            if (candidate == player || !candidate.isAlive() || candidate.isSpectator()) continue;
            double d = player.squaredDistanceTo(candidate);
            if (d <= nearestSq) { nearestSq = d; target = candidate; }
        }

        // Mirror the direction of an opponent's ender pearl. Only process each
        // projectile once; keep the throw on the same flight vector.
        EnderPearlEntity incomingPearl = null;
        double nearestPearlSq = 32.0D * 32.0D;
        for (EnderPearlEntity pearl : client.world.getEntitiesByClass(
                EnderPearlEntity.class, player.getBoundingBox().expand(32.0D),
                e -> e.isAlive() && e.getOwner() instanceof net.minecraft.entity.player.PlayerEntity
                        && e.getOwner() != player && e.getId() != pvpObservedPearlId)) {
            double pearlDistance = player.squaredDistanceTo(pearl);
            if (pearlDistance < nearestPearlSq) {
                nearestPearlSq = pearlDistance;
                incomingPearl = pearl;
            }
        }
        if (incomingPearl != null && pvpChasePearlCooldown == 0
                && pvpChasePearlTicks == 0 && pvpPearlTicks == 0) {
            int pearlSlot = findHotbarItem(player, net.minecraft.item.Items.ENDER_PEARL);
            if (pearlSlot >= 0) {
                Vec3d flight = incomingPearl.getVelocity();
                double horizontalFlight = Math.hypot(flight.x, flight.z);
                if (flight.lengthSquared() > 0.0001D && horizontalFlight > 0.001D) {
                    float pearlYaw = (float)Math.toDegrees(Math.atan2(-flight.x, flight.z));
                    float pearlPitch = (float)-Math.toDegrees(Math.atan2(flight.y, horizontalFlight));
                    player.setYaw(pearlYaw);
                    player.setPitch(Math.max(-60.0F, Math.min(60.0F, pearlPitch)));
                    player.getInventory().setSelectedSlot(pearlSlot);
                    pvpObservedPearlId = incomingPearl.getId();
                    pvpChasePearlTicks = 4;
                    pvpChasePearlCooldown = 100;
                    setBotKey(client.options.useKey, true);
                }
            } else {
                pvpObservedPearlId = incomingPearl.getId();
            }
        }

        if (target == null) {
            if (pvpChasePearlTicks > 0) {
                setBotKey(client.options.useKey, true);
                setBotKey(client.options.forwardKey, false);
                setBotKey(client.options.sprintKey, false);
                return;
            }
            setBotKey(client.options.forwardKey, false);
            setBotKey(client.options.backKey, false);
            setBotKey(client.options.leftKey, false);
            setBotKey(client.options.rightKey, false);
            setBotKey(client.options.sprintKey, false);
            setBotKey(client.options.jumpKey, false);
            setBotKey(client.options.attackKey, false);
            setBotKey(client.options.useKey, false);
            pvpYawVelocity *= 0.65F;
            pvpPitchVelocity *= 0.65F;
            return;
        }

        double dx = target.getX() - player.getX();
        double dy = target.getEyeY() - player.getEyeY();
        double dz = target.getZ() - player.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double distance = Math.sqrt(nearestSq);

        // Detect a sudden opponent teleport (commonly an ender-pearl escape).
        // Throw our pearl toward the newly observed target position, then resume pursuit.
        if (pvpTrackedTargetId != target.getId()) {
            pvpTrackedTargetId = target.getId();
            pvpLastTargetX = target.getX();
            pvpLastTargetY = target.getY();
            pvpLastTargetZ = target.getZ();
            pvpHasLastTargetPosition = true;
        } else if (pvpHasLastTargetPosition) {
            double targetJump = Math.sqrt(
                    Math.pow(target.getX() - pvpLastTargetX, 2.0D)
                    + Math.pow(target.getY() - pvpLastTargetY, 2.0D)
                    + Math.pow(target.getZ() - pvpLastTargetZ, 2.0D));
            if (targetJump >= 5.5D && distance >= 5.0D && distance <= 32.0D
                    && player.getHealth() > 7.0F && pvpChasePearlCooldown == 0
                    && pvpChasePearlTicks == 0 && pvpPearlTicks == 0) {
                int chasePearlSlot = findHotbarItem(player, net.minecraft.item.Items.ENDER_PEARL);
                if (chasePearlSlot >= 0) {
                    player.getInventory().setSelectedSlot(chasePearlSlot);
                    setBotKey(client.options.useKey, true);
                    pvpChasePearlTicks = 4;
                    pvpChasePearlCooldown = 100;
                }
            }
            pvpLastTargetX = target.getX();
            pvpLastTargetY = target.getY();
            pvpLastTargetZ = target.getZ();
        }

        boolean shouldDisengage = health <= 7.0F || (health <= 9.0F && target.getHealth() >= health + 3.0F);
        if (!pvpRetreatLocked && shouldDisengage) pvpRetreatLocked = true;
        boolean retreat = pvpRetreatLocked;
        boolean targetVisible = hasPvpLineOfSight(client, target);
        float wantedYaw;
        float wantedPitch;
        boolean hasRouteToTarget = true;
        if (targetVisible) {
            pvpPath.clear();
            pvpPathIndex = 0;
            pvpPathScanTicks = 0;
            pvpPathTargetId = target.getId();
            wantedYaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
            wantedPitch = (float)-Math.toDegrees(Math.atan2(dy, Math.max(0.001D, horizontal)));
        } else {
            if (pvpPathTargetId != target.getId()) {
                pvpPath.clear();
                pvpPathIndex = 0;
                pvpPathScanTicks = 0;
                pvpPathTargetId = target.getId();
            }
            if (pvpPathScanTicks-- <= 0) {
                pvpPath.clear();
                pvpPath.addAll(findPvpPath(client, target));
                pvpPathIndex = 0;
                pvpPathScanTicks = 8;
            }
            while (pvpPathIndex < pvpPath.size()) {
                BlockPos node = pvpPath.get(pvpPathIndex);
                if (Math.hypot(node.getX() + 0.5D - player.getX(), node.getZ() + 0.5D - player.getZ()) < 0.72D
                        && Math.abs(node.getY() - player.getBlockY()) <= 1) pvpPathIndex++;
                else break;
            }
            if (pvpPathIndex < pvpPath.size()) {
                BlockPos node = pvpPath.get(pvpPathIndex);
                double routeDx = node.getX() + 0.5D - player.getX();
                double routeDz = node.getZ() + 0.5D - player.getZ();
                wantedYaw = (float)Math.toDegrees(Math.atan2(-routeDx, routeDz));
                wantedPitch = 0.0F;
            } else {
                wantedYaw = player.getYaw();
                wantedPitch = 0.0F;
                hasRouteToTarget = false;
            }
        }

        // Recover from a real knockback: use a pearl toward the opponent when available,
        // then eat a golden apple and resume the normal pursuit/combat loop.
        double knockbackSpeed = Math.hypot(player.getVelocity().x, player.getVelocity().z);
        if (player.hurtTime > 0 && knockbackSpeed > 0.28D && pvpKnockbackCooldown == 0
                && pvpChasePearlTicks == 0 && pvpPearlTicks == 0) {
            int pearlSlot = findHotbarItem(player, net.minecraft.item.Items.ENDER_PEARL);
            int appleSlot = findHotbarItem(player, net.minecraft.item.Items.ENCHANTED_GOLDEN_APPLE);
            if (appleSlot < 0) appleSlot = findHotbarItem(player, net.minecraft.item.Items.GOLDEN_APPLE);
            if (pearlSlot >= 0) {
                player.setYaw(wantedYaw);
                player.setPitch(Math.max(-45.0F, Math.min(45.0F, wantedPitch)));
                player.getInventory().setSelectedSlot(pearlSlot);
                setBotKey(client.options.useKey, true);
                pvpChasePearlTicks = 4;
                pvpChasePearlCooldown = 100;
                pvpKnockbackEatPending = appleSlot >= 0;
            } else if (appleSlot >= 0) {
                player.getInventory().setSelectedSlot(appleSlot);
                pvpEating = true;
                pvpEatStarted = false;
                pvpEatingSlot = appleSlot;
            }
            pvpKnockbackCooldown = 80;
        }

        // PvP aim must follow vertical movement quickly. The previous low-acceleration
        // smoothing accumulated pitch lag and made the camera drift toward the sky.
        float yawError = wrapDegrees(wantedYaw - player.getYaw());
        float pitchError = wantedPitch - player.getPitch();
        // Acceleration-limited view control: small per-tick changes avoid camera snaps
        // and damp oscillation when a target jumps or briefly disappears behind cover.
        float desiredYawVelocity = clampTurn(yawError * 0.18F, 4.2F);
        float desiredPitchVelocity = clampTurn(pitchError * 0.16F, 1.7F);
        pvpYawVelocity += clampTurn(desiredYawVelocity - pvpYawVelocity, 0.28F);
        pvpPitchVelocity += clampTurn(desiredPitchVelocity - pvpPitchVelocity, 0.16F);
        if (Math.abs(yawError) < 0.18F && Math.abs(pvpYawVelocity) < 0.12F) pvpYawVelocity = 0.0F;
        if (Math.abs(pitchError) < 0.18F && Math.abs(pvpPitchVelocity) < 0.10F) pvpPitchVelocity = 0.0F;
        player.setYaw(player.getYaw() + pvpYawVelocity);
        player.setPitch(Math.max(-35.0F, Math.min(35.0F, player.getPitch() + pvpPitchVelocity)));

        // Critical-health recovery: below 5 HP, escape until a pearl is ready,
        // throw it away from the opponent, eat a golden apple, then resume pursuit.
        if (pvpLowHealthRecovery) {
            float escapeYaw = wantedYaw + 180.0F;
            float escapeError = wrapDegrees(escapeYaw - player.getYaw());
            float escapeStep = clampTurn(escapeError * 0.34F, 10.0F);
            player.setYaw(player.getYaw() + escapeStep);
            pvpYawVelocity = escapeStep;
            player.setPitch(player.getPitch() + clampTurn(-player.getPitch(), 1.8F));

            if (!pvpLowHealthPearlThrown && pvpPearlCooldown == 0 && pvpPearlTicks == 0) {
                int pearlSlot = findHotbarItem(player, net.minecraft.item.Items.ENDER_PEARL);
                if (pearlSlot >= 0) {
                    player.getInventory().setSelectedSlot(pearlSlot);
                    setBotKey(client.options.useKey, true);
                    pvpPearlTicks = 3;
                    pvpPearlCooldown = 100;
                    pvpLowHealthPearlThrown = true;
                } else {
                    pvpLowHealthPearlThrown = true;
                }
            }

            if (pvpPearlTicks > 0) {
                pvpPearlTicks--;
                setBotKey(client.options.useKey, pvpPearlTicks > 0);
                if (pvpPearlTicks == 0) setBotKey(client.options.useKey, false);
            }

            if (pvpLowHealthPearlThrown && pvpPearlTicks == 0 && !pvpEating) {
                int appleSlot = findHotbarItem(player, net.minecraft.item.Items.ENCHANTED_GOLDEN_APPLE);
                if (appleSlot < 0) appleSlot = findHotbarItem(player, net.minecraft.item.Items.GOLDEN_APPLE);
                if (appleSlot >= 0) {
                    player.getInventory().setSelectedSlot(appleSlot);
                    pvpEating = true;
                    pvpEatStarted = false;
                    pvpEatingSlot = appleSlot;
                } else {
                    pvpLowHealthRecovery = false;
                    pvpRetreatLocked = false;
                    if (pvpSwordSlot >= 0) player.getInventory().setSelectedSlot(pvpSwordSlot);
                }
            }

            if (pvpEating) {
                if (player.isUsingItem()) pvpEatStarted = true;
                if (pvpEatStarted && !player.isUsingItem()) {
                    pvpEating = false;
                    pvpEatStarted = false;
                    pvpEatingSlot = -1;
                    pvpLowHealthRecovery = false;
                    pvpRetreatLocked = false;
                    if (pvpSwordSlot >= 0) player.getInventory().setSelectedSlot(pvpSwordSlot);
                    setBotKey(client.options.useKey, false);
                } else {
                    setBotKey(client.options.useKey, true);
                }
            } else if (pvpPearlTicks == 0) {
                setBotKey(client.options.useKey, false);
            }

            setBotKey(client.options.forwardKey, true);
            setBotKey(client.options.backKey, false);
            setBotKey(client.options.leftKey, false);
            setBotKey(client.options.rightKey, false);
            setBotKey(client.options.sprintKey, true);
            setBotKey(client.options.jumpKey, false);
            setBotKey(client.options.attackKey, false);
            return;
        }

        // A low-health escape is a continuous action: pearl first, then eat while sprinting away.
        if (retreat) {
            float escapeYaw = wantedYaw + 180.0F;
            float escapeError = wrapDegrees(escapeYaw - player.getYaw());
            // Use an independent, decisive escape turn. Mixing the old combat
            // tracking velocity with this turn made the bot run almost straight
            // toward its previous heading when no pearl was available.
            float escapeStep = clampTurn(escapeError * 0.34F, 10.0F);
            player.setYaw(player.getYaw() + escapeStep);
            pvpYawVelocity = escapeStep;
            player.setPitch(player.getPitch() + clampTurn(-player.getPitch(), 1.8F));

            if (pvpPearlTicks > 0) {
                pvpPearlTicks--;
                setBotKey(client.options.useKey, pvpPearlTicks == 1);
                if (pvpPearlTicks == 0) {
                    setBotKey(client.options.useKey, false);
                    if (pvpSwordSlot >= 0) player.getInventory().setSelectedSlot(pvpSwordSlot);
                }
            } else if (health <= 9.0F && pvpPearlCooldown == 0) {
                int pearlSlot = findHotbarItem(player, net.minecraft.item.Items.ENDER_PEARL);
                if (pearlSlot >= 0) {
                    player.getInventory().setSelectedSlot(pearlSlot);
                    setBotKey(client.options.useKey, true);
                    pvpPearlTicks = 3;
                    pvpPearlCooldown = 100;
                }
            }

            // Prefer golden apples; use steak only when no golden apple is available.
            if (!pvpEating && pvpPearlTicks == 0) {
                int foodSlot = -1;
                if (health <= 10.0F) {
                    foodSlot = findHotbarItem(player, net.minecraft.item.Items.ENCHANTED_GOLDEN_APPLE);
                    if (foodSlot < 0) foodSlot = findHotbarItem(player, net.minecraft.item.Items.GOLDEN_APPLE);
                    if (foodSlot < 0) foodSlot = findHotbarItem(player, net.minecraft.item.Items.COOKED_BEEF);
                }
                if (foodSlot >= 0) {
                    pvpEating = true;
                    pvpEatStarted = false;
                    pvpEatingSlot = foodSlot;
                    player.getInventory().setSelectedSlot(foodSlot);
                }
            }

            if (pvpEating) {
                if (player.isUsingItem()) pvpEatStarted = true;
                if (pvpEatStarted && !player.isUsingItem()) {
                    pvpEating = false;
                    pvpEatStarted = false;
                    pvpEatingSlot = -1;
                    if (pvpSwordSlot >= 0) player.getInventory().setSelectedSlot(pvpSwordSlot);
                } else {
                    setBotKey(client.options.useKey, true);
                }
            } else if (pvpPearlTicks == 0) {
                setBotKey(client.options.useKey, false);
            }

            setBotKey(client.options.forwardKey, true);
            setBotKey(client.options.backKey, false);
            setBotKey(client.options.leftKey, false);
            setBotKey(client.options.rightKey, false);
            setBotKey(client.options.sprintKey, true);
            setBotKey(client.options.jumpKey, false);
            setBotKey(client.options.attackKey, false);
            return;
        }

        // If a food item was started before the opponent moved back into range, finish it
        // without cancelling the use action. Movement remains available while eating.
        if (pvpEating) {
            if (player.isUsingItem()) pvpEatStarted = true;
            if (pvpEatStarted && !player.isUsingItem()) {
                pvpEating = false;
                pvpEatStarted = false;
                pvpEatingSlot = -1;
                if (pvpSwordSlot >= 0) player.getInventory().setSelectedSlot(pvpSwordSlot);
            } else {
                setBotKey(client.options.useKey, true);
                setBotKey(client.options.forwardKey, distance > 2.8D);
                setBotKey(client.options.sprintKey, distance > 2.8D);
                setBotKey(client.options.backKey, false);
                setBotKey(client.options.attackKey, false);
                return;
            }
        } else {
            setBotKey(client.options.useKey, false);
        }
        if (pvpChasePearlTicks > 0) setBotKey(client.options.useKey, true);

        // Keep combo pressure at normal melee reach. Critical styles use a tighter
        // spacing window, but never sacrifice target tracking to slow camera easing.
        boolean criticalMode = pvpMode == 0 || pvpMode == 2;
        double preferredRange = criticalMode ? 2.35D : 2.70D;
        double retreatRange = criticalMode ? 1.85D : 2.15D;
        boolean closing = !targetVisible ? hasRouteToTarget : horizontal > preferredRange;
        boolean tooClose = horizontal < retreatRange;
        boolean combatRange = targetVisible && !closing && !tooClose;
        boolean orbit = pvpMode == 1 && combatRange;
        if (pvpStrafeTicks > 0) pvpStrafeTicks--;
        else { pvpStrafeLeft = !pvpStrafeLeft; pvpStrafeTicks = 12 + RANDOM.nextInt(13); }

        setBotKey(client.options.forwardKey, closing);
        setBotKey(client.options.backKey, tooClose);
        // Keep the critical jump stable instead of strafing out of the hit window.
        setBotKey(client.options.leftKey, orbit && pvpStrafeLeft);
        setBotKey(client.options.rightKey, orbit && !pvpStrafeLeft);

        boolean attackReady = player.getAttackCooldownProgress(0.5F) >= 0.90F;
        boolean validCriticalFall = !player.isOnGround() && player.fallDistance > 0.10F
                && !player.isClimbing() && !player.isTouchingWater() && !player.isInLava()
                && !player.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.BLINDNESS)
                && !player.hasVehicle();

        // Start a single jump when the sword is ready; strike on the descending part.
        boolean jumpForCrit = criticalMode && combatRange && player.isOnGround()
                && pvpJumpDelay == 0 && attackReady;
        setBotKey(client.options.jumpKey, jumpForCrit);

        // Sprinting prevents vanilla criticals. Keep it off through take-off and fall.
        boolean sprintingMovement = closing || tooClose || orbit;
        setBotKey(client.options.sprintKey, sprintingMovement && !(criticalMode && (!player.isOnGround() || jumpForCrit)));

        double hitRange = criticalMode ? 2.85D : 3.05D;
        boolean inReach = targetVisible && horizontal <= hitRange && Math.abs(dy) <= 2.35D;
        // Do not gate the attack on a narrow camera-angle window: attackEntity()
        // targets the entity directly, while the server performs its own reach check.
        // The old aimReady gate could suppress every swing while the target jumped.
        boolean descending = validCriticalFall && player.getVelocity().y < -0.015D;
        boolean shouldAttack = criticalMode ? (descending && attackReady) : attackReady;

        // Ensure the sword is actually in hand before sending the attack interaction.
        if (pvpSwordSlot >= 0 && player.getInventory().selectedSlot != pvpSwordSlot) {
            player.getInventory().setSelectedSlot(pvpSwordSlot);
        }

        if (inReach && pvpAttackDelay == 0 && shouldAttack && target.isAlive()) {
            client.interactionManager.attackEntity(player, target);
            player.swingHand(Hand.MAIN_HAND);
            pvpAttackDelay = criticalMode ? 2 : 1;
            pvpComboStep++;
            if (criticalMode) pvpJumpDelay = 4 + RANDOM.nextInt(3);
        }
    }

    private static boolean hasPvpLineOfSight(MinecraftClient client, net.minecraft.entity.player.PlayerEntity target) {
        Vec3d from = client.player.getEyePos();
        Vec3d to = target.getEyePos();
        var hit = client.world.raycast(new net.minecraft.world.RaycastContext(
                from, to, net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
                net.minecraft.world.RaycastContext.FluidHandling.NONE, client.player));
        return hit.getType() == HitResult.Type.MISS || hit.getPos().squaredDistanceTo(to) < 0.20D;
    }

    /** Finds a walkable grid route to a cell from which the opponent becomes visible. */
    private static List<BlockPos> findPvpPath(MinecraftClient client, net.minecraft.entity.player.PlayerEntity target) {
        BlockPos start = client.player.getBlockPos().toImmutable();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Map<BlockPos, BlockPos> parent = new HashMap<>();
        queue.add(start);
        parent.put(start, start);
        BlockPos goal = null;
        while (!queue.isEmpty() && parent.size() < 1800) {
            BlockPos current = queue.removeFirst();
            double tx = target.getX() - (current.getX() + 0.5D);
            double tz = target.getZ() - (current.getZ() + 0.5D);
            double targetDistance = Math.hypot(tx, tz);
            if (targetDistance <= 3.4D && Math.abs(target.getY() - current.getY()) <= 3
                    && hasPvpLineOfSightFrom(client, current, target)) {
                goal = current;
                break;
            }
            for (int[] dir : WALK_DIRECTIONS) {
                for (int dy : new int[]{0, 1, -1}) {
                    BlockPos next = current.add(dir[0], dy, dir[1]).toImmutable();
                    if (parent.containsKey(next)) continue;
                    if (Math.abs(next.getX() - start.getX()) > 24
                            || Math.abs(next.getZ() - start.getZ()) > 24
                            || Math.abs(next.getY() - start.getY()) > 5) continue;
                    if (!canWalkBetween(client, current, next, dir[0], dir[1])) continue;
                    parent.put(next, current);
                    queue.addLast(next);
                }
            }
            if (isClimbableAt(client, current) || isClimbableAt(client, current.up())) {
                for (int dy : new int[]{1, -1}) {
                    BlockPos next = current.up(dy).toImmutable();
                    if (!parent.containsKey(next) && Math.abs(next.getY() - start.getY()) <= 5
                            && isClearBodySpace(client, next)) {
                        parent.put(next, current);
                        queue.addLast(next);
                    }
                }
            }
        }
        if (goal == null || goal.equals(start)) return Collections.emptyList();
        List<BlockPos> path = new ArrayList<>();
        BlockPos cursor = goal;
        while (!cursor.equals(start) && path.size() < 120) {
            path.add(cursor);
            cursor = parent.get(cursor);
            if (cursor == null) return Collections.emptyList();
        }
        Collections.reverse(path);
        return smoothWanderPath(client, path);
    }

    private static boolean hasPvpLineOfSightFrom(MinecraftClient client, BlockPos feet,
            net.minecraft.entity.player.PlayerEntity target) {
        Vec3d from = new Vec3d(feet.getX() + 0.5D, feet.getY() + 1.62D, feet.getZ() + 0.5D);
        Vec3d to = target.getEyePos();
        var hit = client.world.raycast(new net.minecraft.world.RaycastContext(
                from, to, net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
                net.minecraft.world.RaycastContext.FluidHandling.NONE, client.player));
        return hit.getType() == HitResult.Type.MISS || hit.getPos().squaredDistanceTo(to) < 0.20D;
    }

    private static int findSwordSlot(net.minecraft.entity.player.PlayerEntity player) {
        for (int i = 0; i < 9; i++) {
            if (player.getInventory().getStack(i).getItem() instanceof net.minecraft.item.SwordItem) return i;
        }
        return -1;
    }

    private static int findHotbarItem(net.minecraft.entity.player.PlayerEntity player, net.minecraft.item.Item item) {
        for (int i = 0; i < 9; i++) if (player.getInventory().getStack(i).isOf(item)) return i;
        return -1;
    }

    private static int findFoodSlot(net.minecraft.entity.player.PlayerEntity player) {
        for (int i = 0; i < 9; i++) {
            var stack = player.getInventory().getStack(i);
            if (stack.get(net.minecraft.component.DataComponentTypes.FOOD) != null && !stack.isOf(net.minecraft.item.Items.ROTTEN_FLESH)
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
            setBotKey(client.options.forwardKey, false);
            setBotKey(client.options.sprintKey, false);
            minerTarget = null;
            minerScanTicks = 12;
            return;
        }

        float steerYaw = current + clampTurn(difference, 70.0F) + chosenOffset;
        float approachError = wrapDegrees(steerYaw - current);
        float wantedSpeed = clampTurn(approachError * 0.22F, 4.8F);
        minerYawVelocity += clampTurn(wantedSpeed - minerYawVelocity, 0.62F);
        player.setYaw(current + minerYawVelocity);
        player.setPitch(player.getPitch() + clampTurn(-player.getPitch(), 0.35F));
        setBotKey(client.options.forwardKey, true);
        setBotKey(client.options.sprintKey, sprintEnabled && Math.hypot(dx, dz) > 9.0 && bestScore > 0);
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
             || id.equals("tuff") || id.equals("calcite")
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

                    // Never lock onto a block hidden behind another block:
                    // the mining loop cannot break it and used to get stuck retrying it.
                    if (raycastMinerTarget(client, pos) == null) continue;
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
        if (minerEnabled) {
            enabled = false;
            pvpEnabled = false;
            walkPath.clear();
            walkPathIndex = 0;
            walkYawVelocity = 0.0F;
        }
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


    private static float wrapDegrees(float angle) {
        angle %= 360.0F;
        if (angle >= 180.0F) angle -= 360.0F;
        if (angle < -180.0F) angle += 360.0F;
        return angle;
    }

    public static boolean enabled() { return enabled; }
    public static boolean pvpEnabled() { return pvpEnabled; }
    public static int pvpMode() { return pvpMode; }
    public static void startPvpMode(int mode) {
        pvpMode = Math.max(0, Math.min(2, mode));
        pvpEnabled = true;
        enabled = false;
        minerEnabled = false;
        walkPath.clear();
        walkPathIndex = 0;
        pvpAttackDelay = 0;
        pvpJumpDelay = 0;
        pvpComboStep = 0;
        pvpStrafeTicks = 0;
        pvpPrePotionPending = true;
        pvpPrePotionTicks = 0;
        pvpPotionSlot = -1;
        pvpPreSplashPending = true;
        pvpPreSplashTicks = 0;
        pvpRetreatLocked = false;
        pvpLowHealthRecovery = false;
        pvpLowHealthTriggered = false;
        pvpLowHealthPearlThrown = false;
        pvpPath.clear();
        pvpPathIndex = 0;
        pvpPathScanTicks = 0;
        pvpPathTargetId = -1;
        pvpSwordSlot = -1;
        pvpPearlTicks = 0;
        pvpPearlCooldown = 0;
        pvpChasePearlTicks = 0;
        pvpChasePearlCooldown = 0;
        pvpTrackedTargetId = -1;
        pvpHasLastTargetPosition = false;
        pvpEating = false;
        pvpEatStarted = false;
        pvpEatingSlot = -1;
        pvpRetreatLocked = false;
        pvpYawVelocity = 0.0F;
        pvpPitchVelocity = 0.0F;
        release();
    }
    public static void togglePvp() {
        if (pvpEnabled) {
            pvpEnabled = false;
            release();
        } else {
            startPvpMode(2);
        }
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