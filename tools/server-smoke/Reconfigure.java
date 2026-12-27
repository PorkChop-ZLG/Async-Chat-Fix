package lab.asyncchat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Isolated loopback server only. Same configuration operations as DebugConfigCommand. */
@Mod("acf_reconfiguration_test")
public final class Reconfigure {
    private ServerPlayer target;
    private int ticks;

    public Reconfigure() {
        NeoForge.EVENT_BUS.addListener(this::chat);
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    private void chat(ServerChatEvent event) {
        if (event.getUsername().equals("AsyncChatLab") && event.getRawText().equals("acf_reconfigure")) {
            target = event.getPlayer();
            ticks = 0;
        }
    }

    private void tick(ServerTickEvent.Post event) {
        if (target == null) return;
        if (++ticks == 8) {
            System.out.println("ACF-CONFIG begin");
            target.connection.switchToConfig();
        }
        if (ticks < 20) return;
        for (var connection : event.getServer().getConnection().getConnections()) {
            if (connection.getPacketListener() instanceof ServerConfigurationPacketListenerImpl config
                    && config.getOwner().getId().equals(target.getUUID())) {
                target = null;
                System.out.println("ACF-CONFIG resume");
                config.returnToWorld();
                break;
            }
        }
    }
}
