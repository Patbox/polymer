package eu.pb4.polymer.soundpatcher.mixin.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import eu.pb4.polymer.soundpatcher.api.SoundPatcher;
import eu.pb4.polymer.soundpatcher.impl.CoreBridge;
import eu.pb4.polymer.soundpatcher.impl.SoundRemapperImpl;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;

import java.util.Optional;
import java.util.function.Consumer;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    @WrapOperation(method = "playBlockFallSound", at = @At(value = "INVOKE", target = "Ljava/util/Optional;ifPresent(Ljava/util/function/Consumer;)V"))
    private void playSoundCorrectlyForBlocks(Optional instance, @NotNull Consumer<?> action, Operation<Void> original, @Local BlockState state) {
        if (((Object) this) instanceof ServerPlayer player
                && SoundRemapperImpl.ignoreExceptionsOpt(CoreBridge.getClientSideSoundGroup(state, player), BlockSoundSet::fallSound)) {
            try (var t = SoundRemapperImpl.ignorePlaySoundExclusion()) {
                original.call(instance, action);
            }
        } else {
            original.call(instance, action);
        }
    }
}
