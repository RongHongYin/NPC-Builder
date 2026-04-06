package com.npcbuilder.npcbuilder;

import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.channel.ChannelFutureListener;
import java.lang.reflect.Field;
import java.net.InetSocketAddress;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import org.jspecify.annotations.Nullable;

/**
 * Connection without a real socket. Outbound packets are discarded; inbound protocol is wired by {@code PlayerList.placeNewPlayer}.
 */
public class NpcFakeClientConnection extends Connection {
    private static final Field CHANNEL_FIELD = lookupField("channel");
    private static final Field ADDRESS_FIELD = lookupField("address");

    public NpcFakeClientConnection() {
        super(PacketFlow.SERVERBOUND);
        // PlayerList.placeNewPlayer accesses connection.channel().attr(...).
        // A fake connection must still expose a non-null channel instance.
        EmbeddedChannel embedded = new EmbeddedChannel();
        Connection.configureInMemoryPipeline(embedded.pipeline(), PacketFlow.SERVERBOUND);
        this.configurePacketHandler(embedded.pipeline());
        forceSet(CHANNEL_FIELD, this, embedded);
        forceSet(ADDRESS_FIELD, this, new InetSocketAddress("127.0.0.1", 0));
    }

    @Override
    public void setReadOnly() {}

    @Override
    public void send(Packet<?> packet) {}

    @Override
    public void send(Packet<?> packet, @Nullable ChannelFutureListener sendListener) {}

    @Override
    public void send(Packet<?> packet, @Nullable ChannelFutureListener sendListener, boolean flush) {}

    @Override
    public void setListenerForServerboundHandshake(PacketListener packetListener) {}

    private static Field lookupField(String name) {
        try {
            Field field = Connection.class.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to access Connection." + name, e);
        }
    }

    private static void forceSet(Field field, Object target, Object value) {
        try {
            field.set(target, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Failed to set " + field.getName(), e);
        }
    }
}
