package dev.paraf0x.quickcommands.client;

import dev.paraf0x.quickcommands.core.CommandFilter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Sends a command as if typed. Counting is not done here: Fabric's ClientSendMessageEvents.COMMAND fires inside
 * ClientPacketListener.sendCommand, so every command sent through here is counted exactly once by the event handler.
 */
public final class Sender {
    private static final Logger LOG = LoggerFactory.getLogger("quick-commands");

    private Sender() {}

    public static void send(String command) {
        String cmd = CommandFilter.normalize(command);
        if (cmd.isEmpty()) return;
        ClientPacketListener conn = Minecraft.getInstance().getConnection();
        if (conn == null) {
            LOG.info("Not connected, command not sent: /{}", cmd.split(" ", 2)[0]);
            return;
        }
        conn.sendCommand(cmd);
    }
}
