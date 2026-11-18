package dev.paraf0x.quickcommands.mixin;

import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(RecipeBookComponent.class)
public interface RecipeBookComponentAccessor {
    /** Left edge of the open recipe book panel in GUI pixels. */
    @Invoker("getXOrigin")
    int quickcommands$xOrigin();
}
