package eu.pb4.polymer.core.mixin.other;

import eu.pb4.polymer.core.impl.interfaces.PolymerIdMapper;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.BuiltinRegistryBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BuiltinRegistryBuilder.class, priority = 1500)
public class BuiltinRegistryBuilderMixin {
    @Shadow
    @Final
    private WritableRegistry<WritableRegistry<?>> registry;

    @Inject(method = "freeze", at = @At("TAIL"))
    private void reorderEntries(CallbackInfo ci) {
        if (this.registry.containsKey(Registries.BLOCK.identifier())) {
            ((PolymerIdMapper<?>) Block.BLOCK_STATE_REGISTRY).polymer$reorderEntries();
        }
        if (this.registry.containsKey(Registries.FLUID.identifier())) {
            ((PolymerIdMapper<?>) Fluid.FLUID_STATE_REGISTRY).polymer$reorderEntries();
        }
    }
}
