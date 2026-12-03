package eu.pb4.polymer.rsm.api;

import eu.pb4.polymer.rsm.impl.CompatStatus;
import eu.pb4.polymer.rsm.impl.ModProtocolImplUtils;
import net.minecraft.resources.Identifier;

public class ModProtocolHackUtils {
    private ModProtocolHackUtils() {}

    public static void clearRequirement(Identifier identifier) {
        if (CompatStatus.FABRIC_MOD_PROTOCOL) {
            try {
                ModProtocolImplUtils.clearRequirement(identifier);
            } catch (Throwable e) {
                e.printStackTrace();
            }
        }
    }

    public static void removeProtocol(Identifier identifier) {
        if (CompatStatus.FABRIC_MOD_PROTOCOL) {
            try {
                ModProtocolImplUtils.removeProtocol(identifier);
            } catch (Throwable e) {
                e.printStackTrace();
            }
        }
    }
}
