package com.tacztycoon.network;

import com.tacztycoon.quest.QuestDefs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.function.Supplier;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Server -> client: the whole quest book (chapter JSON, gzipped). */
public record QuestDefsPacket(byte[] data) {

    public static QuestDefsPacket of(QuestDefs defs) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (GZIPOutputStream gz = new GZIPOutputStream(bos)) {
            gz.write(defs.json.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return new QuestDefsPacket(bos.toByteArray());
    }

    public String json() {
        try (GZIPInputStream gz = new GZIPInputStream(new ByteArrayInputStream(data))) {
            return new String(gz.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "[]";
        }
    }

    public static void encode(QuestDefsPacket msg, FriendlyByteBuf buf) {
        buf.writeByteArray(msg.data);
    }

    public static QuestDefsPacket decode(FriendlyByteBuf buf) {
        return new QuestDefsPacket(buf.readByteArray(1 << 20));
    }

    public static void handle(QuestDefsPacket msg, Supplier<NetworkEvent.Context> ctx) {
        if (ctx.get().getDirection().getReceptionSide().isClient()) {
            String json = msg.json();
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.tacztycoon.client.quest.QuestClient.setDefs(QuestDefs.parse(json)));
        }
    }
}
