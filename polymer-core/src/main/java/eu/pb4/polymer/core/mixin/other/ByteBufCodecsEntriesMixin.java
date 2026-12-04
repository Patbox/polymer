package eu.pb4.polymer.core.mixin.other;


import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import eu.pb4.polymer.core.api.block.PolymerBlockUtils;
import eu.pb4.polymer.core.api.utils.PolymerSyncedObject;
import eu.pb4.polymer.core.impl.interfaces.RegistryEntryRegistry;
import eu.pb4.polymer.core.impl.networking.TransformingPacketCodec;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMap;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;

@Mixin(targets = "net/minecraft/network/codec/ByteBufCodecs", priority = 500)
public interface ByteBufCodecsEntriesMixin {
    @SuppressWarnings("unchecked")
    @ModifyReturnValue(method = "registry", at = @At("TAIL"))
    private static <T> StreamCodec<RegistryFriendlyByteBuf, T> wrapWithModifier(StreamCodec<RegistryFriendlyByteBuf, T> original, @Local(argsOnly = true) ResourceKey registryKey) {
        return TransformingPacketCodec.encodeOnly(original, (byteBuf, val) -> {
            var player = PacketContext.get();
            if (player == null) {
                return val;
            }

            var registry = player.orElseThrow(PacketContext.REGISTRY_ACCESS).lookupOrThrow(registryKey);

            var polymerSyncedObject = PolymerSyncedObject.getSyncedObject(registry, val);
            if (polymerSyncedObject != null) {
                var obj = polymerSyncedObject.getPolymerReplacement(val, player);

                if (obj != null) {
                    return (T) obj;
                } else {
                    return (T) registry.byId(0);
                }
            }
            return val;
        });
    }

    @SuppressWarnings("unchecked")
    @ModifyReturnValue(method = "holderRegistry", at = @At("TAIL"))
    private static <T> StreamCodec<RegistryFriendlyByteBuf, Holder<T>> wrapWithModifierHolder(StreamCodec<RegistryFriendlyByteBuf, Holder<T>> original, @Local(argsOnly = true) ResourceKey registryKey) {
        return TransformingPacketCodec.encodeOnly(original, (byteBuf, val) -> {
            var player = PacketContext.get();
            if (player == null) {
                return val;
            }

            var registry = player.orElseThrow(PacketContext.REGISTRY_ACCESS).lookupOrThrow(registryKey);

            var polymerSyncedObject = PolymerSyncedObject.getSyncedObject(registry, val.value());
            if (polymerSyncedObject != null) {
                var obj = polymerSyncedObject.getPolymerReplacement(val.value(), player);

                if (obj != null) {
                    //noinspection unchecked
                    return (Holder<T>) registry.wrapAsHolder(obj);
                } else {
                    //noinspection unchecked
                    return (Holder<T>) registry.getAny().orElseThrow();
                }
            }
            return val;
        });
    }
}