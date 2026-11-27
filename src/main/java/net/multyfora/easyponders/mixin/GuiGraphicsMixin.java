package net.multyfora.easyponders.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.multyfora.easyponders.ui.EditorOpener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsMixin {
    @ModifyArg(method = "renderTooltipInternal", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;positionTooltip(IIIIII)Lorg/joml/Vector2ic;"),
            index = 0)
    private int easyponders$tooltipWidth(int width) {
        return Math.round(width / EditorOpener.drawScale());
    }

    @ModifyArg(method = "renderTooltipInternal", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;positionTooltip(IIIIII)Lorg/joml/Vector2ic;"),
            index = 1)
    private int easyponders$tooltipHeight(int height) {
        return Math.round(height / EditorOpener.drawScale());
    }
}
