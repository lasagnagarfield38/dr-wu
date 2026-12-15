package com.drwu.rotp_drwu.action;

import com.drwu.rotp_drwu.network.DrWuNetwork;
import com.drwu.rotp_drwu.util.DustForm;
import com.drwu.rotp_drwu.util.Possession;
import com.github.standobyte.jojo.action.ActionTarget;
import com.github.standobyte.jojo.action.stand.StandAction;
import com.github.standobyte.jojo.power.impl.stand.IStandPower;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

/**
 * Gravel Transformation (toggle). Flesh -> gravel swarm. Gravel -> reform.
 * Mid-infiltration it aborts; while possessing it pulls the swarm out of the mob and reforms.
 */
public class DrWuParticleForm extends StandAction {

    public DrWuParticleForm(StandAction.Builder builder) {
        super(builder);
    }

    @Override
    public void onPerform(World world, LivingEntity user, IStandPower power, ActionTarget target) {
        if (world.isClientSide() || !(user instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) user;

        int state = DrWuNetwork.getState(player);
        if (state == DrWuNetwork.POSSESS || state == DrWuNetwork.INFILTRATE) {
            Entity mob = ((ServerWorld) world).getEntity(DrWuNetwork.getTarget(player));
            if (mob instanceof MobEntity) {
                Possession.release((MobEntity) mob);
            }
            if (state == DrWuNetwork.POSSESS) {
                return; // reformed out of the mob
            }
        }
        if (DustForm.isActive(player)) {
            DustForm.exit(player, false); // refuses if there's no room to reform
        } else if (!player.isPassenger()) {
            DustForm.enter(player);
        }
    }
}
