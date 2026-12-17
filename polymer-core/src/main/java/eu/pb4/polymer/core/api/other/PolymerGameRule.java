package eu.pb4.polymer.core.api.other;

import eu.pb4.polymer.core.api.utils.PolymerSyncedObject;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.gamerules.GameRule;

import java.util.function.Predicate;

public class PolymerGameRule implements PolymerSyncedObject<GameRule<?>> {
    private final Predicate<PacketContext> canSyncRaw;

    private PolymerGameRule(Predicate<PacketContext> canSyncRaw) {
        this.canSyncRaw = canSyncRaw;
    }

    public static <T> GameRule<T> registerOverlay(GameRule<T> event) {
        PolymerSyncedObject.setSyncedObject(BuiltInRegistries.GAME_RULE, event, new PolymerGameRule(_ -> false));
        return event;
    }

    public static <T> GameRule<T> registerOverlay(GameRule<T> event, Predicate<PacketContext> canSyncRaw) {
        PolymerSyncedObject.setSyncedObject(BuiltInRegistries.GAME_RULE, event, new PolymerGameRule(canSyncRaw));
        return event;
    }

    @Override
    public GameRule<?> getPolymerReplacement(GameRule<?> object, PacketContext context) {
        return object;
    }

    @Override
    public boolean canSyncRawToClient(PacketContext context) {
        return this.canSyncRaw.test(context);
    }
}
