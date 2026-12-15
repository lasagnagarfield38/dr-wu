package com.drwu.rotp_drwu.action;

import java.util.List;

import com.drwu.rotp_drwu.util.DustFx;
import com.github.standobyte.jojo.action.ActionTarget;
import com.github.standobyte.jojo.action.stand.StandAction;
import com.github.standobyte.jojo.power.impl.stand.IStandPower;

import net.minecraft.entity.LivingEntity;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

/**
 * Gravel Cloud. Canon: the particles have no power of their own - inhaled, they just trigger an allergic
 * reaction (and Wu can mix in ground-up sleeping pills). So: no damage, only choking/drowsiness effects.
 * Higher resolve = more "sleeping pills".
 */
public class DrWuDustCloud extends StandAction {
    private static final double RANGE = 6.0;

    public DrWuDustCloud(StandAction.Builder builder) {
        super(builder);
    }

    @Override
    public void onPerform(World world, LivingEntity user, IStandPower power, ActionTarget target) {
        if (world.isClientSide()) return;
        Vector3d look = user.getLookAngle();
        Vector3d eye = user.getEyePosition(1.0F);

        AxisAlignedBB area = user.getBoundingBox().expandTowards(look.scale(RANGE)).inflate(1.5);
        List<LivingEntity> victims = world.getEntitiesOfClass(LivingEntity.class, area,
                e -> e != user && e.isAlive() && !e.isAlliedTo(user));

        int level = power.getResolveLevel();
        int ticks = 100 + 20 * level;
        for (LivingEntity victim : victims) {
            // allergic reaction
            victim.addEffect(new EffectInstance(Effects.CONFUSION, ticks + 60, 0));
            victim.addEffect(new EffectInstance(Effects.BLINDNESS, ticks, 0));
            victim.addEffect(new EffectInstance(Effects.WEAKNESS, ticks, 0));
            victim.addEffect(new EffectInstance(Effects.MOVEMENT_SLOWDOWN, ticks, 1));
            // sleeping pills
            if (level >= 3) {
                victim.addEffect(new EffectInstance(Effects.MOVEMENT_SLOWDOWN, ticks, 4));
                victim.addEffect(new EffectInstance(Effects.DIG_SLOWDOWN, ticks, 2));
            }
        }

        if (world instanceof ServerWorld) {
            DustFx.cone((ServerWorld) world, eye.x, eye.y, eye.z, look.x, look.y, look.z, RANGE);
        }
    }
}
