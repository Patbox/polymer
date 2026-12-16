package eu.pb4.polymer.soundpatcher.mixin.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import eu.pb4.polymer.soundpatcher.impl.CoreBridge;
import eu.pb4.polymer.soundpatcher.impl.SoundPatchImpl;
import eu.pb4.polymer.soundpatcher.impl.SoundRemapperImpl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;


@Mixin(BlockItem.class)
public abstract class BlockItemMixin {
    @Shadow
    protected abstract @Nullable Holder<SoundEvent> getPlaceSound(BlockSoundSet blockSoundSet);

    @Shadow
    protected abstract boolean mustSurvive();

    @WrapOperation(method = "place(Lnet/minecraft/world/item/context/BlockPlaceContext;)Lnet/minecraft/world/InteractionResult;", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private void wrapPlaySound(Level instance, Entity entity, BlockPos blockPos, Holder holder, SoundSource soundSource, float v, float a, Operation<Void> original, @Local(ordinal = 1) BlockState state) {
        original.call(instance,
                SoundRemapperImpl.ignoreExceptions(CoreBridge.getClientSideSoundGroup(state, entity, instance), this::getPlaceSound) ? null : entity,
                blockPos, holder, soundSource, v, a);
    }

}
