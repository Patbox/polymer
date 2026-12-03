package eu.pb4.polymer.rsm.impl;

import net.fabricmc.fabric.api.modprotocol.v1.ModProtocolRegistry;
import net.fabricmc.fabric.impl.modprotocol.ModProtocolManager;
import net.minecraft.resources.Identifier;

public class ModProtocolImplUtils {
    public static void clearRequirement(Identifier identifier) {
        var original = ModProtocolRegistry.get(identifier);
        if (original == null) {
            return;
        }

        removeProtocol(identifier);
        ModProtocolRegistry.register(original.id(), original.name(), original.version(), "");
    }

    public static void removeProtocol(Identifier identifier) {
        if (ModProtocolRegistry.get(identifier) == null) {
            return;
        }

        ModProtocolManager.REQUIRED_ON_CLIENT.removeIf(protocol -> protocol.id().equals(identifier));
        ModProtocolManager.REQUIRED_ON_SERVER.removeIf(protocol -> protocol.id().equals(identifier));
        ModProtocolManager.SYNCED_PROTOCOLS.removeIf(protocol -> protocol.id().equals(identifier));
        ModProtocolManager.LOCAL_MOD_PROTOCOLS.removeIf(protocol -> protocol.id().equals(identifier));
        ModProtocolManager.LOCAL_MOD_PROTOCOLS_BY_ID.remove(identifier);
    }
}
