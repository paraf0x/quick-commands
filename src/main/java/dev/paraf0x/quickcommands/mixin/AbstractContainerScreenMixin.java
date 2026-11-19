package dev.paraf0x.quickcommands.mixin;

import dev.paraf0x.quickcommands.ui.InventoryColumn;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void quickcommands$scroll(double mx, double my, double sx, double sy, CallbackInfoReturnable<Boolean> cir) {
        var col = InventoryColumn.of(this);
        if (col != null && col.modal()) cir.setReturnValue(true);
    }
}
