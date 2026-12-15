package com.drwu.rotp_drwu.network;

import com.drwu.rotp_drwu.DrWuAddon;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;

/**
 * Tells every nearby client what form an entity is in, so the gravel swarm can be drawn
 * (and the possession camera set up). The state also lives in the entity's persistent NBT.
 */
public final class DrWuNetwork {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(DrWuAddon.MOD_ID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    /** Entity states. */
    public static final int NONE = 0;
    public static final int DUST = 1;        // body is a gravel swarm
    public static final int INFILTRATE = 2;  // swarm is streaming into targetId
    public static final int POSSESS = 3;     // fused inside mob targetId, controlling it

    private static final String KEY_STATE = DrWuAddon.MOD_ID + ":state";
    private static final String KEY_TARGET = DrWuAddon.MOD_ID + ":state_target";

    private DrWuNetwork() {}

    public static void init() {
        CHANNEL.registerMessage(0, StatePacket.class, StatePacket::encode, StatePacket::decode, StatePacket::handle);
    }

    public static int getState(Entity e) {
        return e.getPersistentData().getInt(KEY_STATE);
    }

    public static int getTarget(Entity e) {
        return e.getPersistentData().getInt(KEY_TARGET);
    }

    public static void setState(Entity e, int state, int target) {
        CompoundNBT data = e.getPersistentData();
        if (state == NONE) {
            data.remove(KEY_STATE);
            data.remove(KEY_TARGET);
        } else {
            data.putInt(KEY_STATE, state);
            data.putInt(KEY_TARGET, target);
        }
        if (!e.level.isClientSide()) {
            CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> e),
                    new StatePacket(e.getId(), state, target));
        }
    }

    /** Catch a newly-tracking player up on an entity's current state. */
    public static void sendCurrentTo(ServerPlayerEntity to, Entity e) {
        int state = getState(e);
        if (state != NONE) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> to), new StatePacket(e.getId(), state, getTarget(e)));
        }
    }
}
