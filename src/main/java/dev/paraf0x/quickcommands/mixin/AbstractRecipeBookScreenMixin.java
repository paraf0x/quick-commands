package dev.paraf0x.quickcommands.mixin;

import dev.paraf0x.quickcommands.client.ClickLog;
import dev.paraf0x.quickcommands.ui.InventoryColumn;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Input entry points the inventory screen inherits from here; the column gets them before the recipe book. */
@Mixin(AbstractRecipeBookScreen.class)
public abstract class AbstractRecipeBookScreenMixin {
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void quickcommands$click(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        var col = InventoryColumn.of(this);
        if (col != null && col.mouseClicked(event)) cir.setReturnValue(true);
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void quickcommands$key(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        var col = InventoryColumn.of(this);
        if (col != null && col.keyPressed(event)) cir.setReturnValue(true);
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void quickcommands$char(CharacterEvent event, CallbackInfoReturnable<Boolean> cir) {
        var col = InventoryColumn.of(this);
        if (col != null && col.charTyped(event)) cir.setReturnValue(true);
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void quickcommands$drag(MouseButtonEvent event, double dx, double dy, CallbackInfoReturnable<Boolean> cir) {
        var col = InventoryColumn.of(this);
        if (col != null) ClickLog.handler("column.mouseDragged", event.button(), event.x(), event.y(), col.modal());
        if (col != null && col.modal()) cir.setReturnValue(true);
    }
}
