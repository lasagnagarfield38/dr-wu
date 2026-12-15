package com.drwu.rotp_drwu.util;

import com.drwu.rotp_drwu.DrWuAddon;
import com.drwu.rotp_drwu.init.InitStands;
import com.drwu.rotp_drwu.network.DrWuNetwork;
import com.github.standobyte.jojo.power.impl.stand.IStandPower;

import net.minecraft.entity.Entity;
import net.minecraft.entity.FlyingEntity;
import net.minecraft.entity.IRangedAttackMob;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.attributes.ModifiableAttributeInstance;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.monster.BlazeEntity;
import net.minecraft.entity.monster.CreeperEntity;
import net.minecraft.entity.monster.VexEntity;
import net.minecraft.entity.passive.BatEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.entity.projectile.ProjectileHelper;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.pathfinding.FlyingPathNavigator;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Hand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.EntityRayTraceResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;

/**
 * Bone Possession (canon: Doctor Wu, JoJolion ch. 79-82).
 *
 *  1. INFILTRATE: the user's gravel swarm streams into the target's head. A "beacon stone" paralyzes the
 *     victim (AI off, can't move) for about a second.
 *  2. POSSESS: the swarm has fused with the mob's bones. The user's view moves INTO the mob (camera is the
 *     mob's eyes, the body is hidden); the mob copies the user's look direction and walks / flies where the
 *     user's movement keys point. Under the hood the (hidden) user is a passenger so vanilla input packets
 *     reach the server, but nothing about it looks or feels like riding.
 *  3. Reform: sneak / Gravel Transformation, time or stamina out, or the mob dies.
 */
public final class Possession {
    private static final String TAG = DrWuAddon.MOD_ID + ":possession";
    private static final String OWNER = "owner";
    private static final String TICKS = "ticks";
    private static final String WINDUP = "windup";
    private static final String PREV_NO_GRAVITY = "prevNoGravity";
    private static final String LAST_ATTACK = "lastAttack";

    public static final int WINDUP_TICKS = 25;
    public static final double MAX_RANGE = 10.0;
    public static final float STAMINA_PER_TICK = 1.0F;

    private Possession() {}

    public static boolean isPossessed(Entity e) {
        return e.getPersistentData().contains(TAG);
    }

    public static MobEntity getPossessed(PlayerEntity player) {
        Entity vehicle = player.getVehicle();
        return vehicle instanceof MobEntity && isPossessed(vehicle) ? (MobEntity) vehicle : null;
    }

    public static boolean canPossess(Entity e) {
        return e instanceof MobEntity
                && !(e instanceof EnderDragonEntity)
                && !(e instanceof WitherEntity)
                && !isPossessed(e)
                && !e.isVehicle();
    }

    // ---------------------------------------------------------------- phase 1: infiltrate

    public static boolean begin(ServerPlayerEntity player, MobEntity mob, int controlTicks) {
        if (!canPossess(mob) || player.isPassenger()) return false;
        if (player.distanceToSqr(mob) > MAX_RANGE * MAX_RANGE) return false;
        if (!DustForm.isActive(player)) {
            DustForm.enter(player); // you have to be gravel to get in
        }

        CompoundNBT tag = new CompoundNBT();
        tag.putUUID(OWNER, player.getUUID());
        tag.putInt(TICKS, controlTicks);
        tag.putInt(WINDUP, WINDUP_TICKS);
        tag.putBoolean(PREV_NO_GRAVITY, mob.isNoGravity());
        mob.getPersistentData().put(TAG, tag);
        setAiEnabled(mob, false);

        DrWuNetwork.setState(player, DrWuNetwork.INFILTRATE, mob.getId());
        return true;
    }

    // ---------------------------------------------------------------- phase 2: engage

    private static void engage(ServerPlayerEntity player, MobEntity mob) {
        DustForm.clear(player);
        DustForm.endFlight(player);
        if (!player.startRiding(mob, true)) {
            release(mob);
            return;
        }
        DrWuNetwork.setState(player, DrWuNetwork.POSSESS, mob.getId());
        if (player.level instanceof ServerWorld) {
            DustFx.burst((ServerWorld) player.level, mob, false);
        }
    }

    // ---------------------------------------------------------------- release

    public static void release(MobEntity mob) {
        CompoundNBT data = mob.getPersistentData();
        if (!data.contains(TAG)) return;
        CompoundNBT tag = data.getCompound(TAG);
        data.remove(TAG);

        setAiEnabled(mob, true);
        mob.setNoGravity(tag.getBoolean(PREV_NO_GRAVITY));
        mob.setTarget(null);
        // the foreign gravel leaves the body: a coughing fit
        mob.addEffect(new EffectInstance(Effects.CONFUSION, 80, 0));
        mob.addEffect(new EffectInstance(Effects.MOVEMENT_SLOWDOWN, 60, 1));

        if (mob.level instanceof ServerWorld) {
            ServerWorld world = (ServerWorld) mob.level;
            Entity owner = tag.hasUUID(OWNER) ? world.getEntity(tag.getUUID(OWNER)) : null;
            if (owner instanceof ServerPlayerEntity) {
                ServerPlayerEntity p = (ServerPlayerEntity) owner;
                int state = DrWuNetwork.getState(p);
                if (state == DrWuNetwork.POSSESS) {
                    if (p.getVehicle() == mob) {
                        p.stopRiding();
                    }
                    p.removeEffect(Effects.INVISIBILITY);
                    DrWuNetwork.setState(p, DrWuNetwork.NONE, 0);
                } else if (state == DrWuNetwork.INFILTRATE) {
                    DrWuNetwork.setState(p, DustForm.isActive(p) ? DrWuNetwork.DUST : DrWuNetwork.NONE, 0);
                }
            }
            DustFx.burst(world, mob, true);
        }
    }

    private static void setAiEnabled(MobEntity mob, boolean enabled) {
        for (Goal.Flag flag : Goal.Flag.values()) {
            if (enabled) {
                mob.goalSelector.enableControlFlag(flag);
                mob.targetSelector.enableControlFlag(flag);
            } else {
                mob.goalSelector.disableControlFlag(flag);
                mob.targetSelector.disableControlFlag(flag);
            }
        }
        if (!enabled) {
            mob.setTarget(null);
            mob.getNavigation().stop();
        }
    }

    // ---------------------------------------------------------------- per-tick

    public static void tickMob(MobEntity mob) {
        if (!(mob.level instanceof ServerWorld)) return;
        ServerWorld world = (ServerWorld) mob.level;
        CompoundNBT tag = mob.getPersistentData().getCompound(TAG);

        Entity ownerEntity = tag.hasUUID(OWNER) ? world.getEntity(tag.getUUID(OWNER)) : null;
        if (!(ownerEntity instanceof ServerPlayerEntity) || !ownerEntity.isAlive()) {
            release(mob);
            return;
        }
        ServerPlayerEntity owner = (ServerPlayerEntity) ownerEntity;

        int windup = tag.getInt(WINDUP);
        if (windup > 0) {
            tickInfiltration(mob, owner, tag, windup);
        } else {
            tickControl(mob, owner, tag);
        }
    }

    /** The beacon stone has the victim paralyzed while the swarm pours in. */
    private static void tickInfiltration(MobEntity mob, ServerPlayerEntity owner, CompoundNBT tag, int windup) {
        if (!DustForm.isActive(owner) || owner.distanceToSqr(mob) > (MAX_RANGE + 4) * (MAX_RANGE + 4)) {
            release(mob);
            return;
        }
        mob.setTarget(null);
        mob.getNavigation().stop();
        Vector3d m = mob.getDeltaMovement();
        mob.setDeltaMovement(0, Math.min(m.y, 0), 0); // frozen in place (can still fall)

        tag.putInt(WINDUP, windup - 1);
        if (windup - 1 <= 0) {
            engage(owner, mob);
        }
    }

    private static void tickControl(MobEntity mob, ServerPlayerEntity owner, CompoundNBT tag) {
        if (owner.getVehicle() != mob) {
            release(mob);
            return;
        }
        int ticks = tag.getInt(TICKS) - 1;
        tag.putInt(TICKS, ticks);
        boolean ok = ticks > 0 && IStandPower.getStandPowerOptional(owner)
                .map(p -> p.getType() == InitStands.STAND_DR_WU.get() && p.consumeStamina(STAMINA_PER_TICK))
                .orElse(false);
        if (!ok) {
            release(mob);
            return;
        }

        mob.setTarget(null);
        mob.getNavigation().stop();
        owner.addEffect(new EffectInstance(Effects.INVISIBILITY, 10, 0, false, false));

        // look where the user looks
        float yaw = owner.yRot;
        mob.yRot = yaw;
        mob.xRot = owner.xRot;
        mob.yBodyRot = yaw;
        mob.yHeadRot = yaw;

        // move where the user's movement keys point
        float forward = owner.zza, strafe = owner.xxa;
        boolean moving = forward != 0 || strafe != 0;
        double vx = 0, vz = 0;
        double speed = walkSpeed(mob);
        if (moving) {
            double len = Math.sqrt(forward * forward + strafe * strafe);
            double f = forward / len, s = strafe / len;
            double rad = Math.toRadians(yaw);
            double sin = Math.sin(rad), cos = Math.cos(rad);
            vx = (s * cos - f * sin) * speed;
            vz = (f * cos + s * sin) * speed;
        }

        Vector3d motion = mob.getDeltaMovement();
        if (isFlyer(mob)) {
            mob.setNoGravity(true);
            double vy = moving ? -Math.sin(Math.toRadians(owner.xRot)) * speed : 0;
            mob.setDeltaMovement(vx, vy, vz);
        } else {
            double vy = motion.y;
            if (moving && mob.horizontalCollision && mob.isOnGround()) {
                vy = 0.42; // hop up one-block steps
            }
            mob.setDeltaMovement(vx, vy, vz);
        }
    }

    private static double walkSpeed(MobEntity mob) {
        ModifiableAttributeInstance attr = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        double base = attr != null ? attr.getValue() : 0.2;
        return MathHelper.clamp(base * 0.9, 0.08, 0.4); // blocks per tick
    }

    private static boolean isFlyer(MobEntity mob) {
        return mob instanceof FlyingEntity || mob instanceof BlazeEntity || mob instanceof BatEntity
                || mob instanceof VexEntity || mob.getNavigation() instanceof FlyingPathNavigator;
    }

    // ---------------------------------------------------------------- attacking

    /** Melee: the mob hits what the user clicked on. */
    public static void meleeAttack(MobEntity mob, Entity target) {
        if (target == null || target == mob || !target.isAlive()) return;
        long now = mob.level.getGameTime();
        CompoundNBT data = mob.getPersistentData();
        if (now - data.getLong(LAST_ATTACK) < 12) return;
        if (mob.distanceToSqr(target) > 16.0) return;
        data.putLong(LAST_ATTACK, now);

        mob.swing(Hand.MAIN_HAND);
        if (mob.getAttribute(Attributes.ATTACK_DAMAGE) != null) {
            mob.doHurtTarget(target);
        } else {
            target.hurt(DamageSource.mobAttack(mob), 2.0F); // cows, pigs, bats... have no attack attribute
        }
    }

    /** The "Controlled Strike" action: shoot (ranged mobs), ignite (creepers), or bite what you aim at. */
    public static void aimedAttack(ServerPlayerEntity player, MobEntity mob) {
        if (mob instanceof CreeperEntity) {
            ((CreeperEntity) mob).ignite();
            return;
        }
        double reach = 24.0;
        Vector3d start = mob.getEyePosition(1.0F);
        Vector3d look = player.getLookAngle();
        Vector3d end = start.add(look.scale(reach));
        AxisAlignedBB box = mob.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0);
        EntityRayTraceResult hit = ProjectileHelper.getEntityHitResult(player.level, mob, start, end, box,
                e -> e instanceof LivingEntity && e.isAlive() && e != mob && e != player);
        if (hit == null) return;

        Entity target = hit.getEntity();
        if (mob instanceof IRangedAttackMob && target instanceof LivingEntity) {
            ((IRangedAttackMob) mob).performRangedAttack((LivingEntity) target, 1.0F);
        } else {
            meleeAttack(mob, target);
        }
    }
}
