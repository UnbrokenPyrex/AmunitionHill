package com.tacztycoon.network;

import com.tacztycoon.client.ClientData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/**
 * Server -> client, Operation Last Stand: the state (phase, landing zone, whether anyone was evacuated) or, for an evacuated
 * player, the numbers for the credits (which then open).
 */
public record FinalePacket(int kind, int phase, long lz, boolean evacuated, long[] stats) {
    public static final int STATE = 0;
    public static final int CREDITS = 1;

    public static FinalePacket state(int phase, @Nullable BlockPos lz, boolean evacuated) {
        return new FinalePacket(STATE, phase, lz == null ? Long.MIN_VALUE : lz.asLong(), evacuated, new long[0]);
    }

    public static FinalePacket credits(long[] stats, boolean first) {
        return new FinalePacket(CREDITS, 0, Long.MIN_VALUE, first, stats);
    }

    public static void encode(FinalePacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.kind);
        buf.writeVarInt(msg.phase);
        buf.writeLong(msg.lz);
        buf.writeBoolean(msg.evacuated);
        buf.writeLongArray(msg.stats);
    }

    public static FinalePacket decode(FriendlyByteBuf buf) {
        return new FinalePacket(buf.readVarInt(), buf.readVarInt(), buf.readLong(), buf.readBoolean(), buf.readLongArray(new long[16]));
    }

    public static void handle(FinalePacket msg, Supplier<NetworkEvent.Context> ctx) {
        if (!ctx.get().getDirection().getReceptionSide().isClient()) {
            return;
        }
        if (msg.kind == STATE) {
            ClientData.setFinale(msg.phase, msg.lz == Long.MIN_VALUE ? null : BlockPos.of(msg.lz), msg.evacuated);
        } else {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.tacztycoon.client.EvacScreen.open(msg.stats, msg.evacuated));
        }
    }
}
