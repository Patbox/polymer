package eu.pb4.polymer.core.mixin.other;


import eu.pb4.polymer.core.api.utils.PolymerSyncedObject;
import eu.pb4.polymer.rsm.api.RegistrySyncUtils;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets = "net/minecraft/network/codec/ByteBufCodecs$35", priority = 500)
public abstract class ByteBufCodecsHolderMixin {
    @Shadow
    @Final
    private ResourceKey val$registryKey;

    @SuppressWarnings({"unchecked", "rawtypes"})
    @ModifyVariable(method = "encode(Lnet/minecraft/network/RegistryFriendlyByteBuf;Lnet/minecraft/core/Holder;)V", at = @At("HEAD"), argsOnly = true)
    private Holder<?> polymer$changeData(Holder<?> val, RegistryFriendlyByteBuf buf) {
        var player = PacketContext.get();

        if (player == null) {
            return val;
        }

        var registry = (Registry<Object>) player.orElseThrow(PacketContext.REGISTRY_ACCESS).lookupOrThrow(this.val$registryKey);

        if (PolymerSyncedObject.getSyncedObject(registry, val.value()) instanceof PolymerSyncedObject syncedObject) {
            var replacement = syncedObject.getPolymerReplacement(val.value(), player);

            if (PolymerSyncedObject.getSyncedObject(registry, replacement) != null) {
                return Holder.direct(replacement);
            }

            return registry.wrapAsHolder(replacement);
        } else if (RegistrySyncUtils.isServerEntry(registry, val.value())) {
            return Holder.direct(val.value());
        }

        return val;
    }

}