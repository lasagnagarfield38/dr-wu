package com.drwu.rotp_drwu.network;

import java.util.function.Supplier;

import com.drwu.rotp_drwu.client.ClientState;

import net.minecraft.network.PacketBuffer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkEvent;

public class StatePacket {
    private final int entityId;
    private final int state;
    private final int target;

    public StatePacket(int entityId, int state, int target) {
        this.entityId = entityId;
        this.state = state;
        this.target = target;
    }

    public static void encode(StatePacket msg, PacketBuffer buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeVarInt(msg.state);
        buf.writeInt(msg.target);
    }

    public static StatePacket decode(PacketBuffer buf) {
        return new StatePacket(buf.readVarInt(), buf.readVarInt(), buf.readInt());
    }

    public static void handle(StatePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientState.set(msg.entityId, msg.state, msg.target)));
        ctx.get().setPacketHandled(true);
    }
}
