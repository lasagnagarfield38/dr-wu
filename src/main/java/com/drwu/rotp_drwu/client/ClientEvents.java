package com.drwu.rotp_drwu.client;

import com.drwu.rotp_drwu.DrWuAddon;
import java.util.ArrayList;

import com.drwu.rotp_drwu.network.DrWuNetwork;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(modid = DrWuAddon.MOD_ID, value = Dist.CLIENT)
public class ClientEvents {
    private static boolean cameraInsideMob;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            ClientState.STATES.clear();
            ClientState.DIRTY.clear();
            SwarmManager.SWARMS.clear();
            cameraInsideMob = false;
            return;
        }
        if (!ClientState.DIRTY.isEmpty()) {
            for (Integer id : new ArrayList<>(ClientState.DIRTY)) {
                Entity e = mc.level.getEntity(id);
                if (e != null) {
                    e.refreshDimensions(); // picks up the tiny gravel hitbox (or restores the body)
                }
            }
            ClientState.DIRTY.clear();
        }
        if (!mc.isPaused()) {
            SwarmManager.tick(mc);
        }
        updateCamera(mc);
    }

    /** While possessing, the view sits in the mob's head. Input and look still belong to the (hidden) player. */
    private static void updateCamera(Minecraft mc) {
        int[] st = ClientState.STATES.get(mc.player.getId());
        if (st != null && st[0] == DrWuNetwork.POSSESS) {
            Entity mob = mc.level.getEntity(st[1]);
            if (mob != null) {
                if (mc.getCameraEntity() != mob) {
                    mc.setCameraEntity(mob);
                }
                cameraInsideMob = true;
                return;
            }
        }
        if (cameraInsideMob) {
            mc.setCameraEntity(mc.player);
            cameraInsideMob = false;
        }
    }

    /** Turn the camera with the player's own mouse look (smooth), not the mob's laggy network-synced rotation. */
    @SubscribeEvent
    public static void onCameraSetup(EntityViewRenderEvent.CameraSetup event) {
        if (!cameraInsideMob) return;
        PlayerEntity p = Minecraft.getInstance().player;
        if (p == null) return;
        float pt = (float) event.getRenderPartialTicks();
        event.setYaw(MathHelper.lerp(pt, p.yRotO, p.yRot));
        event.setPitch(MathHelper.lerp(pt, p.xRotO, p.xRot));
    }

    /** The gravel body replaces the real model. */
    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        if (SwarmManager.hidesBody(event.getPlayer().getId())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && SwarmManager.hidesBody(mc.player.getId())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderWorldLast(RenderWorldLastEvent event) {
        SwarmManager.render(event.getMatrixStack(), event.getPartialTicks());
    }
}
