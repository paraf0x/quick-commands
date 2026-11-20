package dev.paraf0x.quickcommands.mixin;

import dev.paraf0x.quickcommands.ui.InventoryColumn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hooks the quick-commands column into the survival inventory without Fabric screen events. */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
    @Inject(method = "init", at = @At("TAIL"))
    private void quickcommands$init(CallbackInfo ci) {
        var self = (InventoryScreen) (Object) this;
        InventoryColumn.install(Minecraft.getInstance(), self, self.width, self.height);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void quickcommands$render(GuiGraphicsExtractor g, int mx, int my, float partial, CallbackInfo ci) {
        var col = InventoryColumn.of(this);
        if (col != null) col.render(g, mx, my);
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void quickcommands$release(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
        var col = InventoryColumn.of(this);
        if (col != null && col.mouseReleased(event)) cir.setReturnValue(true);
    }
}
