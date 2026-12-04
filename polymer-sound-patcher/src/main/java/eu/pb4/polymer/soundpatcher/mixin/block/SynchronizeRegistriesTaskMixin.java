package eu.pb4.polymer.soundpatcher.mixin.block;

import com.llamalad7.mixinextras.sugar.Local;
import eu.pb4.polymer.soundpatcher.impl.SoundPatchImpl;
import eu.pb4.polymer.soundpatcher.impl.SoundRemapperImpl;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistrySynchronization;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.network.config.SynchronizeRegistriesTask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Mixin(SynchronizeRegistriesTask.class)
public class SynchronizeRegistriesTaskMixin {
    @ModifyArg(method = "lambda$sendRegistries$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/configuration/ClientboundRegistryDataPacket;<init>(Lnet/minecraft/resources/ResourceKey;Ljava/util/List;)V"))
    private static List<RegistrySynchronization.PackedRegistryEntry> swapEntries(List<RegistrySynchronization.PackedRegistryEntry> entries,
                                                                                 @Local(argsOnly = true) ResourceKey<? extends Registry<?>> registry) {
        if (!registry.equals(Registries.BLOCK_SOUND_SET) || SoundPatchImpl.FORCE_DISABLE || (!SoundPatchImpl.VANILLA_BLOCK_SOUNDS && SoundRemapperImpl.SILENCED_BLOCK_SOUNDS.isEmpty())) {
            return entries;
        }

        var copy = new ArrayList<RegistrySynchronization.PackedRegistryEntry>(entries.size());

        var empty = Optional.<Tag>of(new CompoundTag());

        for (var entry : entries) {
            if (SoundPatchImpl.VANILLA_BLOCK_SOUNDS || SoundRemapperImpl.SILENCED_BLOCK_SOUNDS.contains(entry.id())) {
                copy.add(new RegistrySynchronization.PackedRegistryEntry(entry.id(), empty));
            } else {
                copy.add(entry);
            }
        }

        return copy;
    }
}
