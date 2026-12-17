package eu.pb4.polymer.soundpatcher.mixin.block;

import eu.pb4.polymer.soundpatcher.impl.CoreBridge;
import eu.pb4.polymer.soundpatcher.impl.SoundPatchImpl;
import eu.pb4.polymer.soundpatcher.impl.SoundRemapperImpl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.WritableLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin extends Level {
    @Unique
    private final RandomSource soundSeedGenerator = RandomSource.createThreadSafe();

    protected ServerLevelMixin(WritableLevelData levelData, ResourceKey<Level> dimension, RegistryAccess registryAccess, Holder<DimensionType> dimensionTypeRegistration, boolean isClientSide, int maxChainedNeighborUpdates) {
        super(levelData, dimension, registryAccess, dimensionTypeRegistration, isClientSide, maxChainedNeighborUpdates);
    }

    @Shadow
    public abstract List<ServerPlayer> players();



    @Inject(method = "levelEvent", at = @At("TAIL"))
    private void handleSoundEvents(Entity source, int type, BlockPos pos, int data, CallbackInfo ci) {
        if (SoundPatchImpl.FORCE_DISABLE) {
            return;
        }

        if (type == LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK) {
            var state = Block.stateById(data);
            this.sendSoundToPlayersIfNeeded(state, pos, BlockSoundSet::breakSound, 0.5f, 0.8f);
        } else if (type == LevelEvent.PARTICLES_AND_SOUND_DESTROY_PROGRESS) {
            var state = this.getBlockState(pos);
            this.sendSoundToPlayersIfNeeded(state, pos, BlockSoundSet::hitSound, 1 / 8f, 0.5f);
        }
    }

    @Unique
    private void sendSoundToPlayersIfNeeded(BlockState state, BlockPos pos, Function<BlockSoundSet, Optional<Holder<SoundEvent>>> soundGetter, float volume, float pitch) {
        var group = state.getSounds(this);
        var realSound = soundGetter.apply(group);
        if (realSound.isEmpty()) {
            return;
        }

        Packet<?> sound = null;

        for (var player : this.players()) {
            double xd = pos.getX() - player.getX();
            double yd = pos.getY() - player.getY();
            double zd = pos.getZ() - player.getZ();
            if (xd * xd + yd * yd + zd * zd < 64 * 64) {
                if (SoundRemapperImpl.ignoreExceptionsOpt(CoreBridge.getClientSideSoundGroup(state, this, player), soundGetter)) {
                    if (sound == null) {
                        sound = new ClientboundSoundPacket(realSound.orElseThrow(), SoundSource.BLOCKS,
                                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                                (group.volume() + 1.0f) * volume, group.pitch() * pitch,
                                this.soundSeedGenerator.nextLong()
                        );
                    }

                    player.connection.send(sound);
                }
            }
        }
    }
}
