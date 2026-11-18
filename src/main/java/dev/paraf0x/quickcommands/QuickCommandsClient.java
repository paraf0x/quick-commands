package dev.paraf0x.quickcommands;

import com.mojang.brigadier.Command;
import dev.paraf0x.quickcommands.client.ConfigHolder;
import dev.paraf0x.quickcommands.core.CommandFilter;
import dev.paraf0x.quickcommands.ui.InventoryColumn;
import dev.paraf0x.quickcommands.ui.SettingsScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

public final class QuickCommandsClient implements ClientModInitializer {
    private static boolean openSettings;

    private static boolean isClientCommand(String sent) {
        var dispatcher = ClientCommands.getActiveDispatcher();
        String n = CommandFilter.normalize(sent);
        if (dispatcher == null || n.isEmpty()) return false;
        return dispatcher.getRoot().getChild(n.split(" ", 2)[0]) != null;
    }

    @Override
    public void onInitializeClient() {
        // One count per command sent, whether typed in chat or sent by Sender. Fabric fires COMMAND for client commands too
        // (its message mixin runs before the command mixin cancels the send), so those are skipped here.
        ClientSendMessageEvents.COMMAND.register(sent -> {
            if (isClientCommand(sent)) return;
            CommandFilter.key(sent).ifPresent(key -> {
                ConfigHolder.get().usage().record(key);
                ConfigHolder.save();
            });
        });

        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (screen instanceof InventoryScreen inv) InventoryColumn.install(mc, inv, w, h);
        });

        // The chat screen closes in the same tick the command runs, so the screen opens on the next tick.
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) ->
            dispatcher.register(ClientCommands.literal("shortcuts").executes(ctx -> {
                openSettings = true;
                return Command.SINGLE_SUCCESS;
            })));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!openSettings) return;
            openSettings = false;
            mc.gui.setScreen(new SettingsScreen(null));
        });
    }
}
