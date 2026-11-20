package dev.paraf0x.quickcommands.mixin;

import dev.paraf0x.quickcommands.client.ClickLog;
import dev.paraf0x.quickcommands.ui.SettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Logs raw button events while one of our screens is up. Non-fatal so a launcher-side change cannot crash the game. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "onButton", at = @At("HEAD"), require = 0)
    private void quickcommands$raw(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
        try {
            var screen = Minecraft.getInstance().gui.screen();
            if (screen instanceof SettingsScreen || screen instanceof InventoryScreen) {
                ClickLog.raw(info.button(), action, screen.getClass().getSimpleName());
            }
        } catch (RuntimeException ignored) {
            // diagnostics only
        }
    }
}
