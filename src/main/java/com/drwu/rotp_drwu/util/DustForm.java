package com.drwu.rotp_drwu.util;

import com.drwu.rotp_drwu.DrWuAddon;
import com.drwu.rotp_drwu.init.InitStands;
import com.drwu.rotp_drwu.network.DrWuNetwork;
import com.github.standobyte.jojo.power.impl.stand.IStandPower;

import net.minecraft.block.Blocks;
import net.minecraft.entity.EntitySize;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.server.ServerWorld;

/**
 * Gravel Transformation. The body becomes a swarm of gravel (drawn client-side with its own physics).
 *
 * Canon (JJL ch. 79-82): the swarm is hard to attack, drifts on the wind, "quickly catches up" with fleeing
 * targets, slips through plumbing (he travels through a hospital's water supply and sprinkler system), but the
 * granular state limits what he can do and he can be stuck (medical tape, medicinal cement).
 *
 * In-game:
 *  - hitbox shrinks to 0.1 x 0.1, so you fit through any gap bigger than a tenth of a block
 *    (works with partial blocks from chisel-type mods, trapdoors, pipes, fences, panes...)
 *  - fast flight (FLY_SPEED), can't be hurt, can't punch or use items
 *  - sticky things (cobweb, honey) pin you down; every blocked hit costs stamina
 */
public final class DustForm {
    private static final String TAG = DrWuAddon.MOD_ID + ":dust_form";

    /** Creative flight is 0.05. Wu "quickly catches up" with people, so gravel is much quicker than that. */
    public static final float FLY_SPEED = 0.10F;
    /** Side length of the gravel hitbox, in blocks (a chisel "bit" is 1/16 = 0.0625). */
    public static final float GRAVEL_HITBOX = 0.1F;

    public static final float STAMINA_PER_TICK = 1.5F;
    public static final float STAMINA_PER_HIT = 15.0F;
    private static final float STUCK_EXTRA = 3.0F;

    private DustForm() {}

    public static boolean isActive(LivingEntity e) {
        return e.getPersistentData().getBoolean(TAG);
    }

    public static void enter(ServerPlayerEntity player) {
        player.getPersistentData().putBoolean(TAG, true);
        player.refreshDimensions();
        startFlight(player);
        DrWuNetwork.setState(player, DrWuNetwork.DUST, 0);
        if (player.level instanceof ServerWorld) {
            DustFx.burst((ServerWorld) player.level, player, false);
        }
    }

    /**
     * Reform into a body. Returns false (and tells the player) if there is no room for a body nearby,
     * unless forced (out of stamina), in which case it does its best.
     */
    public static boolean exit(ServerPlayerEntity player, boolean force) {
        if (!isActive(player)) return true;

        Vector3d spot = findRoomForBody(player);
        if (spot == null && !force) {
            player.displayClientMessage(new TranslationTextComponent("rotp_drwu.message.no_room"), true);
            return false;
        }

        clear(player); // restores the normal hitbox
        endFlight(player);
        player.removeEffect(Effects.INVISIBILITY);
        if (spot != null) {
            player.teleportTo(spot.x, spot.y, spot.z);
        }
        DrWuNetwork.setState(player, DrWuNetwork.NONE, 0);
        if (player.level instanceof ServerWorld) {
            DustFx.burst((ServerWorld) player.level, player, true);
        }
        return true;
    }

    public static void exit(ServerPlayerEntity player) {
        exit(player, true);
    }

    /** Drop the flag (and the tiny hitbox) without any other effects. */
    public static void clear(LivingEntity e) {
        e.getPersistentData().remove(TAG);
        e.refreshDimensions();
    }

    /** Where a full-size body fits: here, then up, then sideways. */
    private static Vector3d findRoomForBody(ServerPlayerEntity player) {
        EntitySize body = EntityType.PLAYER.getDimensions(); // 0.6 x 1.8
        double x = player.getX(), y = player.getY(), z = player.getZ();
        int[][] offsets = { {0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, 1}, {1, -1}, {-1, -1} };
        for (int dy = 0; dy <= 3; dy++) {
            for (int[] o : offsets) {
                double px = x + o[0] * 0.6, py = y + dy, pz = z + o[1] * 0.6;
                AxisAlignedBB box = body.makeBoundingBox(px, py, pz);
                if (player.level.noCollision(player, box)) {
                    return new Vector3d(px, py, pz);
                }
            }
        }
        return null;
    }

    public static void startFlight(ServerPlayerEntity p) {
        if (p.isCreative() || p.isSpectator()) return;
        p.abilities.mayfly = true;
        p.abilities.flying = true;
        p.abilities.setFlyingSpeed(FLY_SPEED);
        p.onUpdateAbilities();
    }

    public static void endFlight(ServerPlayerEntity p) {
        if (p.isCreative() || p.isSpectator()) return;
        p.abilities.mayfly = false;
        p.abilities.flying = false;
        p.abilities.setFlyingSpeed(0.05F);
        p.onUpdateAbilities();
    }

    public static void tick(ServerPlayerEntity player) {
        BlockPos feet = player.blockPosition();
        BlockPos eyes = new BlockPos(player.getEyePosition(1.0F));
        boolean stuck = player.level.getBlockState(feet).is(Blocks.COBWEB)
                || player.level.getBlockState(eyes).is(Blocks.COBWEB)
                || player.level.getBlockState(feet).is(Blocks.HONEY_BLOCK)
                || player.level.getBlockState(feet.below()).is(Blocks.HONEY_BLOCK);

        float cost = STAMINA_PER_TICK + (stuck ? STUCK_EXTRA : 0);
        boolean ok = IStandPower.getStandPowerOptional(player)
                .map(p -> p.getType() == InitStands.STAND_DR_WU.get() && p.consumeStamina(cost))
                .orElse(false);
        if (!ok || player.isPassenger()) {
            exit(player, true);
            return;
        }

        player.addEffect(new EffectInstance(Effects.INVISIBILITY, 10, 0, false, false));
        if (stuck) {
            // pinned: no drifting until you're free
            player.addEffect(new EffectInstance(Effects.MOVEMENT_SLOWDOWN, 10, 5, false, false));
            if (player.abilities.mayfly && !player.isCreative() && !player.isSpectator()) {
                player.abilities.mayfly = false;
                player.abilities.flying = false;
                player.onUpdateAbilities();
            }
        } else if (!player.abilities.mayfly) {
            startFlight(player);
        }
        player.fallDistance = 0;
    }
}
