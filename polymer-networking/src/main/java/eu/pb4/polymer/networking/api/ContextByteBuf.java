package eu.pb4.polymer.networking.api;

import com.mojang.authlib.GameProfile;
import eu.pb4.polymer.common.impl.CommonImplPacketKeys;
import eu.pb4.polymer.networking.impl.PacketListenerImplExtension;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.IdMapProvider;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;

public class ContextByteBuf extends RegistryFriendlyByteBuf {
    private final PacketContext context;
    private final int version;

    public static ContextByteBuf of(PacketContext context, int version, ByteBuf buf) {
        HolderGetter.Provider holderGetterProvider = null;
        IdMapProvider idMapProvider = null;

        if (buf instanceof RegistryFriendlyByteBuf reg) {
            holderGetterProvider = reg.registries();
            idMapProvider = reg.ids();
        } else {
            var registry = context.get(PacketContext.REGISTRY_ACCESS);
            holderGetterProvider = registry;
            idMapProvider = registry;
        }
        if (holderGetterProvider == null) {
            holderGetterProvider = RegistryAccess.EMPTY;
            idMapProvider = RegistryAccess.EMPTY;
        }

        return new ContextByteBuf(context, version, buf, holderGetterProvider, idMapProvider);
    }

    public ContextByteBuf(PacketContext context, int version, ByteBuf buf, HolderGetter.Provider registryManager, IdMapProvider idMapProvider) {
        super(buf, registryManager, idMapProvider);
        this.context = context;
        this.version = version;
    }

    public static <T extends CustomPacketPayload> StreamCodec<ByteBuf, T> simple(StreamCodec<ContextByteBuf, T> codec) {
        return StreamCodec.of(
                (x, y) -> codec.encode(of(PacketContext.get(), 0, x), y),
                (x) -> codec.decode(of(PacketContext.get(), 0, x)));
    }

    public static <T extends CustomPacketPayload> StreamCodec<ByteBuf, T> versioned(Identifier identifier, StreamCodec<ContextByteBuf, T> codec) {
        return StreamCodec.of(
                (x, y) -> {
                    try {
                        var ctx = PacketContext.get();
                        var version = PolymerNetworking.getSupportedVersion(ctx != null ? ctx.get(PacketContext.CONNECTION) : null, identifier);
                        VarInt.write(x, version);
                        codec.encode(of(ctx, version, x), y);
                    } catch (Throwable e) {
                        e.printStackTrace();
                    }
                },
                (x) -> codec.decode(of(PacketContext.get(), VarInt.read(x), x)));
    }

    public int version() {
        return this.version;
    }

    public Connection clientConnection() {
        return context.orElseThrow(PacketContext.CONNECTION);
    }

    public PacketContext packetContext() {
        return context;
    }
}
