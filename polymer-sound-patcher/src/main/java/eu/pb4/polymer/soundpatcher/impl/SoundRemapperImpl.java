package eu.pb4.polymer.soundpatcher.impl;

import eu.pb4.polymer.common.api.ScopedOverride;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Unit;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.function.Function;

public class SoundRemapperImpl {
    public static final ThreadLocal<Unit> IGNORE_PLAY_SOUND_EXCLUSION = new ThreadLocal<>();

    private static boolean ignored = !SoundPatchImpl.VANILLA_BLOCK_SOUNDS || SoundPatchImpl.FORCE_DISABLE;
    private static final Map<Identifier, Identifier> REMAPPED_SOUND_IDS = new HashMap<>();
    public static final Set<Identifier> SOUND_EXCEPTION_IGNORER = new HashSet<>();
    public static final HashSet<Identifier> SILENCED_BLOCK_SOUNDS = new HashSet<>();

    public static SoundEvent remap(SoundEvent event) {
        if (ignored) {
            return event;
        }

        var id = REMAPPED_SOUND_IDS.get(event.location());
        if (id == null) {
            return event;
        }

        return new SoundEvent(id, event.fixedRange());
    }

    public static boolean register(Identifier from, Identifier to) {
        enable();
        if (REMAPPED_SOUND_IDS.containsKey(from) || ignored) {
            return false;
        }
        REMAPPED_SOUND_IDS.put(from, to);
        SOUND_EXCEPTION_IGNORER.add(from);
        return true;
    }

    public static void enable() {
        ignored = SoundPatchImpl.FORCE_DISABLE;
    }

    public static ScopedOverride ignorePlaySoundExclusion() {
        enable();
        if (SoundRemapperImpl.IGNORE_PLAY_SOUND_EXCLUSION.get() != null || ignored) {
            return ScopedOverride.NO_OP;
        }
        SoundRemapperImpl.IGNORE_PLAY_SOUND_EXCLUSION.set(Unit.INSTANCE);
        return SoundRemapperImpl.IGNORE_PLAY_SOUND_EXCLUSION::remove;
    }

    public static boolean ignoreExceptions(SoundEvent value) {
        if (ignored) {
            return false;
        }

        if (IGNORE_PLAY_SOUND_EXCLUSION.get() != null) {
            return true;
        }

        return SOUND_EXCEPTION_IGNORER.contains(value.location());
    }
    public static boolean ignoreExceptionsOpt(Optional<Holder<BlockSoundSet>> value, Function<BlockSoundSet, Optional<Holder<SoundEvent>>> mapper) {
        return ignoreExceptions(value, mapper.andThen(x -> x.orElse(null)));
    }

    public static boolean ignoreExceptions(Optional<Holder<BlockSoundSet>> value, Function<BlockSoundSet, @Nullable Holder<SoundEvent>> mapper) {
        if (ignored) {
            return false;
        }

        if (IGNORE_PLAY_SOUND_EXCLUSION.get() != null || SoundPatchImpl.VANILLA_BLOCK_SOUNDS) {
            return true;
        }

        if (value.isEmpty()) {
            return false;
        }

        if (SILENCED_BLOCK_SOUNDS.contains(value.orElseThrow().unwrapKey().orElseThrow().identifier())) {
            return true;
        }

        var sound = mapper.apply(value.get().value());

        return sound != null && SOUND_EXCEPTION_IGNORER.contains(sound.value().location());
    }
}
