package com.drwu.rotp_drwu.action;

import com.drwu.rotp_drwu.util.Possession;
import com.github.standobyte.jojo.action.ActionConditionResult;
import com.github.standobyte.jojo.action.ActionTarget;
import com.github.standobyte.jojo.action.stand.StandAction;
import com.github.standobyte.jojo.power.impl.stand.IStandPower;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

/** While possessing: ranged mobs shoot what you aim at (skeleton arrows...), creepers ignite, others bite. */
public class DrWuMobAttack extends StandAction {

    public DrWuMobAttack(StandAction.Builder builder) {
        super(builder);
    }

    @Override
    public ActionConditionResult checkConditions(LivingEntity user, IStandPower power, ActionTarget target) {
        if (!(user instanceof PlayerEntity) || Possession.getPossessed((PlayerEntity) user) == null) {
            return ActionConditionResult.createNegative(new TranslationTextComponent("rotp_drwu.message.not_possessing"));
        }
        return super.checkConditions(user, power, target);
    }

    @Override
    public void onPerform(World world, LivingEntity user, IStandPower power, ActionTarget target) {
        if (world.isClientSide() || !(user instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) user;
        MobEntity mob = Possession.getPossessed(player);
        if (mob != null) {
            Possession.aimedAttack(player, mob);
        }
    }
}
