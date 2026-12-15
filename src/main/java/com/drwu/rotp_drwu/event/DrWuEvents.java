package com.drwu.rotp_drwu.event;

import com.drwu.rotp_drwu.DrWuAddon;
import com.drwu.rotp_drwu.client.ClientState;
import com.drwu.rotp_drwu.network.DrWuNetwork;
import com.drwu.rotp_drwu.util.DustForm;
import com.drwu.rotp_drwu.util.Possession;
import com.github.standobyte.jojo.power.impl.stand.IStandPower;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntitySize;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.DamageSource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(modid = DrWuAddon.MOD_ID)
public class DrWuEvents {

    /** Gravel Transformation upkeep: stamina drain, hazards, effects. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) return;
        if (event.player instanceof ServerPlayerEntity && DustForm.isActive(event.player)) {
            DustForm.tick((ServerPlayerEntity) event.player);
        }
    }

    /** Gravel can't be hurt (except by the void / /kill) but every blocked hit costs stamina. Possessing users are safe too. */
    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        LivingEntity victim = event.getEntityLiving();
        if (!(victim instanceof ServerPlayerEntity)) return;
        DamageSource source = event.getSource();
        if (source.isBypassInvul()) return;
        ServerPlayerEntity player = (ServerPlayerEntity) victim;

        if (DustForm.isActive(player)) {
            event.setCanceled(true);
            // squeezing through gaps / floating in water costs nothing: gravel can't suffocate, drown or fall
            if (source == DamageSource.IN_WALL || source == DamageSource.DROWN || source == DamageSource.FALL
                    || source == DamageSource.FLY_INTO_WALL) {
                return;
            }
            boolean paid = IStandPower.getStandPowerOptional(player)
                    .map(p -> p.consumeStamina(DustForm.STAMINA_PER_HIT)).orElse(false);
            if (!paid) {
                DustForm.exit(player);
            }
        } else if (Possession.getPossessed(player) != null) {
            event.setCanceled(true);
        }
    }

    /** Gravel is tiny: a 0.1 x 0.1 hitbox slips through partial blocks and narrow gaps (runs on client and server). */
    @SubscribeEvent
    public static void onEntitySize(EntityEvent.Size event) {
        Entity e = event.getEntity();
        if (!(e instanceof PlayerEntity) || e.level == null) return;
        boolean gravel = e.level.isClientSide() ? ClientState.isGravelBody(e.getId()) : DustForm.isActive((LivingEntity) e);
        if (gravel) {
            event.setNewSize(EntitySize.fixed(DustForm.GRAVEL_HITBOX, DustForm.GRAVEL_HITBOX));
            event.setNewEyeHeight(DustForm.GRAVEL_HITBOX);
        }
    }

    /** Canon: the granular state limits his ability to act - no punching or using things as gravel. */
    @SubscribeEvent
    public static void onPlayerAttack(AttackEntityEvent event) {
        PlayerEntity player = event.getPlayer();
        if (player.level.isClientSide()) return;

        MobEntity mob = Possession.getPossessed(player);
        if (mob != null) {
            // while possessing, a left-click makes the MOB attack, not the hidden player
            event.setCanceled(true);
            Possession.meleeAttack(mob, event.getTarget());
        } else if (DustForm.isActive(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerInteract(PlayerInteractEvent event) {
        PlayerEntity player = event.getPlayer();
        if (event.isCancelable() && (DustForm.isActive(player) || Possession.getPossessed(player) != null)) {
            event.setCanceled(true);
        }
    }

    /** Steer possessed mobs / run the infiltration. */
    @SubscribeEvent
    public static void onLivingUpdate(LivingUpdateEvent event) {
        LivingEntity living = event.getEntityLiving();
        if (living instanceof MobEntity && !living.level.isClientSide() && Possession.isPossessed(living)) {
            Possession.tickMob((MobEntity) living);
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity living = event.getEntityLiving();
        if (living instanceof MobEntity && Possession.isPossessed(living)) {
            Possession.release((MobEntity) living);
        }
        if (living instanceof ServerPlayerEntity) {
            resetPlayer((ServerPlayerEntity) living);
        }
    }

    /** Tell clients that start tracking an entity what form it is in. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getPlayer() instanceof ServerPlayerEntity) {
            DrWuNetwork.sendCurrentTo((ServerPlayerEntity) event.getPlayer(), event.getTarget());
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PlayerEntity player = event.getPlayer();
        MobEntity mob = Possession.getPossessed(player);
        if (mob != null) {
            Possession.release(mob);
        }
        if (player instanceof ServerPlayerEntity) {
            resetPlayer((ServerPlayerEntity) player);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getPlayer() instanceof ServerPlayerEntity) {
            resetPlayer((ServerPlayerEntity) event.getPlayer());
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getPlayer() instanceof ServerPlayerEntity) {
            resetPlayer((ServerPlayerEntity) event.getPlayer());
        }
    }

    private static void resetPlayer(ServerPlayerEntity player) {
        boolean wasGravel = DustForm.isActive(player) || DrWuNetwork.getState(player) != DrWuNetwork.NONE;
        DustForm.clear(player);
        DrWuNetwork.setState(player, DrWuNetwork.NONE, 0);
        if (wasGravel) {
            DustForm.endFlight(player);
        }
    }
}
