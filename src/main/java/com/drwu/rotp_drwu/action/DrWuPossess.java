package com.drwu.rotp_drwu.action;

import com.drwu.rotp_drwu.util.Possession;
import com.github.standobyte.jojo.action.ActionConditionResult;
import com.github.standobyte.jojo.action.ActionTarget;
import com.github.standobyte.jojo.action.stand.StandAction;
import com.github.standobyte.jojo.power.impl.stand.IStandPower;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

/** Bone Possession: target a mob within 10 blocks. Turns you to gravel, paralyzes it, pours in, takes over. */
public class DrWuPossess extends StandAction {

    public DrWuPossess(StandAction.Builder builder) {
        super(builder);
    }

    @Override
    public TargetRequirement getTargetRequirement() {
        return TargetRequirement.ENTITY;
    }

    @Override
    public ActionConditionResult checkConditions(LivingEntity user, IStandPower power, ActionTarget target) {
        Entity entity = target.getEntity();
        if (!Possession.canPossess(entity) || entity == user) {
            return ActionConditionResult.createNegative(new TranslationTextComponent("rotp_drwu.message.cant_possess"));
        }
        if (user.isPassenger()) {
            return ActionConditionResult.createNegative(new TranslationTextComponent("rotp_drwu.message.already_riding"));
        }
        if (user.distanceToSqr(entity) > Possession.MAX_RANGE * Possession.MAX_RANGE) {
            return ActionConditionResult.createNegative(new TranslationTextComponent("rotp_drwu.message.too_far"));
        }
        return super.checkConditions(user, power, target);
    }

    @Override
    public void onPerform(World world, LivingEntity user, IStandPower power, ActionTarget target) {
        if (world.isClientSide() || !(user instanceof ServerPlayerEntity)) return;
        Entity entity = target.getEntity();
        if (entity instanceof MobEntity) {
            int ticks = 20 * (30 + 10 * power.getResolveLevel());
            Possession.begin((ServerPlayerEntity) user, (MobEntity) entity, ticks);
        }
    }
}
