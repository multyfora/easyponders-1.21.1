package net.multyfora.easyponders.mixin;

import net.createmod.ponder.api.scene.SelectionUtil;
import net.createmod.ponder.foundation.PonderSceneBuildingUtil;
import net.multyfora.easyponders.ponder.importer.ImportRecorder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PonderSceneBuildingUtil.class, remap = false)
public abstract class PonderSceneBuildingUtilMixin {
    @Shadow
    @Final
    private SelectionUtil select;

    @Inject(method = "select", at = @At("HEAD"), cancellable = true)
    private void easyponders$select(CallbackInfoReturnable<SelectionUtil> cir) {
        SelectionUtil tracked = ImportRecorder.select(select);
        if (tracked != null) {
            cir.setReturnValue(tracked);
        }
    }
}
