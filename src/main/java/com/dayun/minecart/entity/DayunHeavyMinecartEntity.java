package com.dayun.minecart.entity;

import com.dayun.minecart.DayunMod;
import com.dayun.minecart.ModConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 大运重型矿车：服务端权威物理、惯性漂移、氮气、三档位、自动追踪与冲撞结算。
 * 覆写 moveAlongTrack / moveOffRail 接管原版矿车动力学，并拆分位移防穿模。
 */
public class DayunHeavyMinecartEntity extends Minecart {
    private static final EntityDataAccessor<Integer> DATA_TIER =
            SynchedEntityData.defineId(DayunHeavyMinecartEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_NITRO_TICKS =
            SynchedEntityData.defineId(DayunHeavyMinecartEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SPEED =
            SynchedEntityData.defineId(DayunHeavyMinecartEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_LATERAL =
            SynchedEntityData.defineId(DayunHeavyMinecartEntity.class, EntityDataSerializers.FLOAT);

    private static final Map<UUID, ServerBossEvent> NITRO_BARS = new HashMap<>();
    private static final Set<String> RUNTIME_FRIENDS = new HashSet<>();
    private static boolean friendsLoaded;

    // 服务端运动状态（水平速度单位：格/秒；垂直速度单位：格/tick）
    private double velocityX;
    private double velocityZ;
    private double verticalVelocity;
    private double actualSpeedBps;
    private float headingYaw;
    private float yawVelocity;
    private float lateralSpeed;

    private boolean inputForward;
    private boolean inputBackward;
    private boolean inputLeft;
    private boolean inputRight;

    private int jumpCooldownTicks;
    private int railSnapCooldown;
    private int nitroRemainingTicks;
    private long nitroCooldownEnd;
    private long upCooldownEnd;
    private long gotoCooldownEnd;
    private long gotoEndTick;
    private UUID gotoTarget;
    private UUID ownerUUID;
    private long lastImpactGlobalTick;
    private int stuckTicks;
    private final Map<UUID, Long> lastHitTargets = new HashMap<>();

    public DayunHeavyMinecartEntity(EntityType<? extends Minecart> type, Level level) {
        super(type, level);
        this.headingYaw = this.getYRot();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_TIER, 0);
        this.entityData.define(DATA_NITRO_TICKS, 0);
        this.entityData.define(DATA_SPEED, 0.0F);
        this.entityData.define(DATA_LATERAL, 0.0F);
    }

    @Override
    protected double getMaxSpeed() {
        return 2.5D; // 50 格/秒，解除原版 8 格/秒上限，由本实体自行仲裁
    }

    @Override
    public void push(Entity entity) {
        // 禁止玩家/生物推挤改变速度
    }

    // ---------------- 存档 ----------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("DayunTier", getTier());
        tag.putInt("DayunNitroRemaining", nitroRemainingTicks);
        tag.putLong("DayunNitroCooldownEnd", nitroCooldownEnd);
        tag.putLong("DayunUpCooldownEnd", upCooldownEnd);
        tag.putLong("DayunGotoCooldownEnd", gotoCooldownEnd);
        tag.putLong("DayunGotoEndTick", gotoEndTick);
        if (gotoTarget != null) tag.putUUID("DayunGotoTarget", gotoTarget);
        if (ownerUUID != null) tag.putUUID("DayunOwner", ownerUUID);
        tag.putDouble("DayunVelX", velocityX);
        tag.putDouble("DayunVelZ", velocityZ);
        tag.putFloat("DayunHeadingYaw", headingYaw);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setTier(tag.getInt("DayunTier"));
        nitroRemainingTicks = tag.getInt("DayunNitroRemaining");
        nitroCooldownEnd = tag.getLong("DayunNitroCooldownEnd");
        upCooldownEnd = tag.getLong("DayunUpCooldownEnd");
        gotoCooldownEnd = tag.getLong("DayunGotoCooldownEnd");
        gotoEndTick = tag.getLong("DayunGotoEndTick");
        gotoTarget = tag.hasUUID("DayunGotoTarget") ? tag.getUUID("DayunGotoTarget") : null;
        ownerUUID = tag.hasUUID("DayunOwner") ? tag.getUUID("DayunOwner") : null;
        velocityX = tag.getDouble("DayunVelX");
        velocityZ = tag.getDouble("DayunVelZ");
        headingYaw = tag.contains("DayunHeadingYaw") ? tag.getFloat("DayunHeadingYaw") : getYRot();
        this.setYRot(headingYaw);
    }

    // ---------------- 公共接口（指令 / 升级 / 网络包） ----------------

    public int getTier() {
        return this.entityData.get(DATA_TIER);
    }

    public void setTier(int tier) {
        this.entityData.set(DATA_TIER, Math.max(0, Math.min(2, tier)));
    }

    public int getNitroRemainingTicks() {
        return nitroRemainingTicks;
    }

    public double getSpeedBps() {
        return this.level().isClientSide ? this.entityData.get(DATA_SPEED) : actualSpeedBps;
    }

    public float getLateralSpeed() {
        return this.entityData.get(DATA_LATERAL);
    }

    public long getGotoCooldownEnd() {
        return gotoCooldownEnd;
    }

    public long getUpCooldownEnd() {
        return upCooldownEnd;
    }

    public void setUpCooldownEnd(long tick) {
        this.upCooldownEnd = tick;
    }

    public void setOwnerUUID(UUID uuid) {
        this.ownerUUID = uuid;
    }

    public void setInput(boolean forward, boolean backward, boolean left, boolean right) {
        this.inputForward = forward;
        this.inputBackward = backward;
        this.inputLeft = left;
        this.inputRight = right;
    }

    public void startAutopilot(ServerPlayer target) {
        this.gotoTarget = target.getUUID();
        this.gotoEndTick = this.level().getGameTime() + (long) (ModConfigs.GOTO_DURATION.get() * 20);
        this.gotoCooldownEnd = this.level().getGameTime() + (long) (ModConfigs.GOTO_COOLDOWN.get() * 20);
        this.inputForward = true;
        playSoundLocal(SoundEvents.ENDER_EYE_DEATH, 0.8F, 1.2F);
    }

    public void stopAutopilot() {
        this.gotoTarget = null;
        this.gotoEndTick = 0;
        this.inputForward = false;
    }

    public void resetAll() {
        setTier(0);
        nitroRemainingTicks = 0;
        this.entityData.set(DATA_NITRO_TICKS, 0);
        nitroCooldownEnd = 0;
        upCooldownEnd = 0;
        gotoCooldownEnd = 0;
        stopAutopilot();
        lastHitTargets.clear();
        velocityX = 0;
        velocityZ = 0;
        actualSpeedBps = 0;
        yawVelocity = 0;
        setDeltaMovement(Vec3.ZERO);
        playSoundLocal(SoundEvents.PISTON_CONTRACT, 1.0F, 0.8F);
    }

    public void playTierEffect() {
        playSoundLocal(SoundEvents.PLAYER_LEVELUP, 1.0F, 1.0F);
        ((ServerLevel) this.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,
                getX(), getY() + 1.0, getZ(), 18, 0.6, 0.5, 0.6, 0.1);
    }

    public void tryJump(ServerPlayer driver) {
        if (jumpCooldownTicks > 0) return;
        if (!this.onGround() && !isOnRailBlock()) return;
        this.verticalVelocity = ModConfigs.JUMP_VELOCITY.get() / 20.0;
        this.railSnapCooldown = 12;
        this.jumpCooldownTicks = (int) (ModConfigs.JUMP_COOLDOWN.get() * 20);
        playSoundLocal(SoundEvents.METAL_STEP, 0.7F, 1.1F);
    }

    public void tryNitro(ServerPlayer driver) {
        long now = this.level().getGameTime();
        if (nitroRemainingTicks > 0 || now < nitroCooldownEnd) {
            driver.displayClientMessage(Component.literal("§e氮气冷却中"), true);
            return;
        }
        int cost = ModConfigs.NITRO_COST.get();
        if (!consumeRedstone(driver, cost)) {
            driver.displayClientMessage(Component.literal("§c红石粉不足（需要 " + cost + " 个）"), true);
            playSoundLocal(SoundEvents.NOTE_BLOCK_BASS.value(), 0.8F, 0.7F);
            return;
        }
        nitroRemainingTicks = (int) (ModConfigs.NITRO_DURATION.get() * 20);
        nitroCooldownEnd = now + nitroRemainingTicks + (long) (ModConfigs.NITRO_COOLDOWN.get() * 20);
        Vec3 forward = headingVector();
        velocityX += forward.x * ModConfigs.NITRO_IMPULSE.get();
        velocityZ += forward.z * ModConfigs.NITRO_IMPULSE.get();
        clampSpeed();
        this.entityData.set(DATA_NITRO_TICKS, nitroRemainingTicks);
        playSoundLocal(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.0F, 1.1F);
        driver.displayClientMessage(Component.literal("§a氮气启动！+60% 极速，持续 " + ModConfigs.NITRO_DURATION.get() + " 秒"), true);
    }

    public static void onPlayerLogout(ServerPlayer player) {
        if (player != null) NITRO_BARS.remove(player.getUUID());
    }

    // ---------------- 主循环 ----------------

    @Override
    public void tick() {
        Vec3 prevPos = this.position();
        if (!this.level().isClientSide) {
            updateServerPhysics();
            this.setYRot(this.headingYaw);
            this.setDeltaMovement(new Vec3(velocityX / 20.0, verticalVelocity, velocityZ / 20.0));
        }
        super.tick();
        if (this.level().isClientSide) return;

        Vec3 delta = this.getDeltaMovement();
        actualSpeedBps = Math.min(Math.hypot(delta.x, delta.z) * 20.0, effectiveMaxSpeed() + 1.0);
        checkImpacts(prevPos, actualSpeedBps);
        this.entityData.set(DATA_SPEED, (float) actualSpeedBps);
        this.entityData.set(DATA_LATERAL, lateralSpeed);
        this.entityData.set(DATA_NITRO_TICKS, nitroRemainingTicks);
        updateFeedback();
    }

    private double effectiveMaxSpeed() {
        double base = ModConfigs.tierSpeed(getTier());
        double nitro = nitroRemainingTicks > 0 ? ModConfigs.NITRO_MULTIPLIER.get() : 1.0;
        return Math.min(base * nitro, ModConfigs.HARD_SPEED_CAP.get());
    }

    private Vec3 headingVector() {
        double rad = Math.toRadians(this.headingYaw);
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
    }

    private void updateServerPhysics() {
        long now = this.level().getGameTime();
        if (nitroRemainingTicks > 0) nitroRemainingTicks--;
        if (jumpCooldownTicks > 0) jumpCooldownTicks--;
        if (railSnapCooldown > 0) railSnapCooldown--;

        // 自动追踪目标检查
        if (gotoTarget != null) {
            ServerPlayer target = this.level().getServer().getPlayerList().getPlayer(gotoTarget);
            if (target == null || target.isSpectator() || target.isCreative()
                    || now >= gotoEndTick || target.level() != this.level()) {
                stopAutopilot();
            } else {
                double dx = target.getX() - getX();
                double dz = target.getZ() - getZ();
                float desiredYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                this.headingYaw = rotateTowards(this.headingYaw, desiredYaw, 6.0F);
                this.inputForward = true;
                this.inputLeft = false;
                this.inputRight = false;
            }
        }

        // 转向惯性
        if (inputLeft) yawVelocity += (float) (ModConfigs.STEER_RATE.get() / 20.0);
        if (inputRight) yawVelocity -= (float) (ModConfigs.STEER_RATE.get() / 20.0);
        yawVelocity *= ModConfigs.STEER_DAMPING.get().floatValue();
        yawVelocity = Math.max(-9.0F, Math.min(9.0F, yawVelocity));
        this.headingYaw += yawVelocity;

        Vec3 heading = headingVector();
        Vec3 right = new Vec3(heading.z, 0.0, -heading.x);
        double forwardSpeed = velocityX * heading.x + velocityZ * heading.z;
        double lateral = velocityX * right.x + velocityZ * right.z;

        double maxSpeed = effectiveMaxSpeed();
        double dt = 1.0 / 20.0;
        if (inputForward) {
            forwardSpeed += ModConfigs.ACCELERATION.get() * dt;
        } else if (inputBackward) {
            // a = v^2 / (2 * d)，使任意初速的刹车距离恒约为 d 格
            double decel = Math.max(2.0, (forwardSpeed * forwardSpeed) / (2.0 * ModConfigs.BRAKE_DISTANCE.get()));
            forwardSpeed -= decel * dt;
        } else {
            forwardSpeed *= 0.985;
        }
        forwardSpeed = Math.max(0.0, Math.min(forwardSpeed, maxSpeed));
        lateral *= ModConfigs.DRIFT_RETENTION.get();
        lateral = Math.max(-maxSpeed * 0.7, Math.min(maxSpeed * 0.7, lateral));
        this.lateralSpeed = (float) lateral;

        this.velocityX = heading.x * forwardSpeed + right.x * lateral;
        this.velocityZ = heading.z * forwardSpeed + right.z * lateral;
        clampSpeed();

        // 氮气尾迹
        if (nitroRemainingTicks > 0 && now % 2 == 0) {
            ((ServerLevel) this.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME,
                    getX() - heading.x * 0.9, getY() + 0.35, getZ() - heading.z * 0.9,
                    2, 0.08, 0.05, 0.08, 0.01);
        }
    }

    private void clampSpeed() {
        double maxSpeed = effectiveMaxSpeed();
        double speed = Math.hypot(velocityX, velocityZ);
        if (speed > maxSpeed && speed > 1e-5) {
            velocityX *= maxSpeed / speed;
            velocityZ *= maxSpeed / speed;
        }
    }

    private static float rotateTowards(float current, float target, float maxDelta) {
        float diff = (target - current + 540.0F) % 360.0F - 180.0F;
        return current + Math.max(-maxDelta, Math.min(maxDelta, diff));
    }

    // ---------------- 接管原版矿车移动（分步防穿模） ----------------

    @Override
    protected void moveAlongTrack(BlockPos pos, BlockState state) {
        applySubstepMove();
    }

    @Override
    protected void comeOffTrack() {
        applySubstepMove();
    }

    private void applySubstepMove() {
        boolean onRail = railSnapCooldown <= 0 && isOnRailBlock();
        if (onRail) {
            BlockPos railPos = this.blockPosition();
            this.setPos(this.getX(), railPos.getY() + 0.1D, this.getZ());
            this.verticalVelocity = 0.0;
        } else {
            this.verticalVelocity = Math.max(-1.2, this.verticalVelocity - 0.08);
        }

        Vec3 delta = new Vec3(velocityX / 20.0, verticalVelocity, velocityZ / 20.0);
        double length = delta.length();
        int steps = Math.max(1, (int) Math.ceil(length / 0.35));
        Vec3 step = delta.scale(1.0 / steps);
        for (int i = 0; i < steps; i++) {
            this.move(MoverType.SELF, step);
            if (this.horizontalCollision) {
                velocityX *= 0.25;
                velocityZ *= 0.25;
                this.horizontalCollision = false;
                break;
            }
        }
        if (this.verticalCollision && verticalVelocity < 0) {
            verticalVelocity = 0;
            this.verticalCollision = false;
        }
        this.setDeltaMovement(delta);
    }

    private boolean isOnRailBlock() {
        return this.level().getBlockState(this.blockPosition()).is(BlockTags.RAILS)
                || this.level().getBlockState(this.blockPosition().below()).is(BlockTags.RAILS);
    }

    // ---------------- 冲撞结算 ----------------

    private void checkImpacts(Vec3 prevPos, double speed) {
        if (speed <= ModConfigs.IMPACT_SPEED_THRESHOLD.get()) return;
        long now = this.level().getGameTime();
        if (now - lastImpactGlobalTick < 3) return;

        AABB swept = new AABB(prevPos, this.position()).inflate(0.85);
        List<LivingEntity> victims = this.level().getEntitiesOfClass(LivingEntity.class, swept);
        boolean hitAny = false;
        for (LivingEntity target : victims) {
            if (this.getPassengers().contains(target)) continue;
            if (isFriendly(target)) continue;
            Long last = lastHitTargets.get(target.getUUID());
            if (last != null && now - last < ModConfigs.IMPACT_COOLDOWN.get() * 20) continue;
            lastHitTargets.put(target.getUUID(), now);
            applyImpact(target, speed);
            hitAny = true;
        }
        if (hitAny) {
            lastImpactGlobalTick = now;
            velocityX *= 0.85;
            velocityZ *= 0.85;
            if (lastHitTargets.size() > 64) {
                lastHitTargets.entrySet().removeIf(e -> now - e.getValue() > 200);
            }
        }
    }

    private void applyImpact(LivingEntity target, double speed) {
        Holder<DamageType> holder = this.level().registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(ModConfigs.IGNORE_ARMOR.get() ? DayunMod.RAM_PIERCE : DayunMod.RAM);
        Entity driver = this.getFirstPassenger();
        DamageSource source = new DamageSource(holder, this, driver != null ? driver : this);
        float damage = (float) ModConfigs.impactDamage(getTier());
        target.hurt(source, damage);

        Vec3 dir = target.position().subtract(this.position());
        dir = new Vec3(dir.x, 0.0, dir.z);
        if (dir.lengthSqr() < 1e-4) dir = headingVector();
        dir = dir.normalize();
        double tierScale = 1.0 + 0.25 * getTier();
        double kbH = ModConfigs.IMPACT_KNOCKBACK_H.get() * tierScale / 20.0;
        double kbV = ModConfigs.IMPACT_KNOCKBACK_V.get() * tierScale / 20.0;
        target.setDeltaMovement(dir.x * kbH, kbV, dir.z * kbH);
        target.hurtMarked = true;

        playSoundLocal(SoundEvents.ANVIL_LAND, 1.0F, 0.9F);
        if (ModConfigs.ENABLE_SOUNDS.get()) {
            this.level().playSound(null, target.blockPosition(), SoundEvents.GENERIC_BIG_FALL,
                    SoundSource.NEUTRAL, 0.9F, 0.8F);
        }
        ((ServerLevel) this.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,
                target.getX(), target.getY() + 0.8, target.getZ(),
                12, 0.4, 0.4, 0.4, 0.15);
    }

    private boolean isFriendly(LivingEntity target) {
        if (!ModConfigs.FRIENDLY_FIRE_IMMUNE.get()) return false;
        if (this.getPassengers().contains(target)) return true;
        Entity driver = this.getFirstPassenger();
        if (driver == target) return true;
        if (driver instanceof Player dp) {
            if (target instanceof Player tp && (dp.getUUID().equals(tp.getUUID()) || dp.isAlliedTo(tp))) return true;
            if (ownerUUID != null && ownerUUID.equals(target.getUUID())) return true;
        }
        loadFriends();
        String uuid = target.getUUID().toString();
        if (RUNTIME_FRIENDS.contains(uuid)) return true;
        if (target instanceof Player tp) {
            return RUNTIME_FRIENDS.stream().anyMatch(e -> e.equalsIgnoreCase(tp.getGameProfile().getName()));
        }
        return false;
    }

    // ---------------- 视听反馈 ----------------

    private void updateFeedback() {
        Entity driver = this.getFirstPassenger();
        if (!(driver instanceof ServerPlayer player)) {
            removeNitroBar(this.getUUID());
            return;
        }
        long now = this.level().getGameTime();
        if (now % Math.max(1, ModConfigs.HUD_REFRESH_TICKS.get()) == 0) {
            String color = getTier() == 2 ? "§c" : getTier() == 1 ? "§e" : "§7";
            StringBuilder text = new StringBuilder(String.format("%s【大运·%s】 %.1f 格/秒",
                    color, ModConfigs.tierName(getTier()), actualSpeedBps));
            if (actualSpeedBps > ModConfigs.IMPACT_SPEED_THRESHOLD.get()) text.append(" §b▸ 冲撞就绪");
            if (nitroRemainingTicks > 0) {
                text.append(String.format(" §a▸ 氮气 %.1fs", nitroRemainingTicks / 20.0));
            } else if (now < nitroCooldownEnd) {
                text.append(String.format(" §8▸ 氮气冷却 %.0fs", (nitroCooldownEnd - now) / 20.0));
            }
            if (now < gotoCooldownEnd) {
                text.append(String.format(" §8▸ /goto %.0fs", (gotoCooldownEnd - now) / 20.0));
            }
            player.displayClientMessage(Component.literal(text.toString()), true);
        }
        updateNitroBar(player);
    }

    private void updateNitroBar(ServerPlayer player) {
        if (!ModConfigs.ENABLE_BOSS_BAR.get()) return;
        ServerBossEvent bar = NITRO_BARS.get(player.getUUID());
        if (nitroRemainingTicks > 0) {
            if (bar == null) {
                bar = new ServerBossEvent(Component.literal("§a氮气冲刺"),
                        BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
                NITRO_BARS.put(player.getUUID(), bar);
                bar.addPlayer(player);
            }
            bar.setProgress((float) Math.max(0.0, nitroRemainingTicks / (ModConfigs.NITRO_DURATION.get() * 20.0)));
        } else if (bar != null) {
            removeNitroBar(player.getUUID());
        }
    }

    private static void removeNitroBar(UUID playerId) {
        ServerBossEvent bar = NITRO_BARS.remove(playerId);
        if (bar != null) bar.setVisible(false);
    }

    private void playSoundLocal(SoundEvent sound, float volume, float pitch) {
        if (ModConfigs.ENABLE_SOUNDS.get()) {
            this.level().playSound(null, this.blockPosition(), sound, SoundSource.NEUTRAL, volume, pitch);
        }
    }

    private static boolean consumeRedstone(ServerPlayer player, int cost) {
        if (cost == 0) return true;
        int available = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(Items.REDSTONE)) available += stack.getCount();
        }
        if (available < cost) return false;
        if (!player.isCreative()) {
            int left = cost;
            for (ItemStack stack : player.getInventory().items) {
                if (left <= 0) break;
                if (!stack.is(Items.REDSTONE)) continue;
                int take = Math.min(left, stack.getCount());
                stack.shrink(take);
                left -= take;
            }
            player.containerMenu.broadcastChanges();
        }
        return true;
    }

    // ---------------- 友军白名单 ----------------

    private static void loadFriends() {
        if (friendsLoaded) return;
        friendsLoaded = true;
        for (String entry : ModConfigs.FRIEND_WHITELIST.get()) {
            RUNTIME_FRIENDS.add(entry.trim());
        }
    }

    public static boolean addFriend(UUID uuid, String name) {
        loadFriends();
        boolean changed = RUNTIME_FRIENDS.add(uuid.toString()) || RUNTIME_FRIENDS.add(name);
        if (changed) ModConfigs.FRIEND_WHITELIST.set(new ArrayList<>(RUNTIME_FRIENDS));
        return changed;
    }

    public static boolean removeFriend(UUID uuid, String name) {
        loadFriends();
        boolean changed = RUNTIME_FRIENDS.remove(uuid.toString()) | RUNTIME_FRIENDS.remove(name);
        if (changed) ModConfigs.FRIEND_WHITELIST.set(new ArrayList<>(RUNTIME_FRIENDS));
        return changed;
    }

    public static String getFriendDisplay() {
        loadFriends();
        return RUNTIME_FRIENDS.isEmpty() ? "（空）" : String.join(", ", RUNTIME_FRIENDS);
    }
}
