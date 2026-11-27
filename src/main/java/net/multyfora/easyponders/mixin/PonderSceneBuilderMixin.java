package net.multyfora.easyponders.mixin;

import net.createmod.ponder.api.scene.EffectInstructions;
import net.createmod.ponder.api.scene.OverlayInstructions;
import net.createmod.ponder.api.scene.SpecialInstructions;
import net.createmod.ponder.api.scene.WorldInstructions;
import net.createmod.ponder.foundation.PonderSceneBuilder;
import net.multyfora.easyponders.ponder.importer.ImportRecorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PonderSceneBuilder.class, remap = false)
public abstract class PonderSceneBuilderMixin {
    @Inject(method = "world", at = @At("HEAD"), cancellable = true)
    private void easyponders$world(CallbackInfoReturnable<WorldInstructions> cir) {
        WorldInstructions recording = ImportRecorder.world((PonderSceneBuilder) (Object) this);
        if (recording != null) {
            cir.setReturnValue(recording);
        }
    }

    @Inject(method = "overlay", at = @At("HEAD"), cancellable = true)
    private void easyponders$overlay(CallbackInfoReturnable<OverlayInstructions> cir) {
        OverlayInstructions recording = ImportRecorder.overlay((PonderSceneBuilder) (Object) this);
        if (recording != null) {
            cir.setReturnValue(recording);
        }
    }

    @Inject(method = "effects", at = @At("HEAD"), cancellable = true)
    private void easyponders$effects(CallbackInfoReturnable<EffectInstructions> cir) {
        EffectInstructions recording = ImportRecorder.effects((PonderSceneBuilder) (Object) this);
        if (recording != null) {
            cir.setReturnValue(recording);
        }
    }

    @Inject(method = "special", at = @At("HEAD"), cancellable = true)
    private void easyponders$special(CallbackInfoReturnable<SpecialInstructions> cir) {
        SpecialInstructions recording = ImportRecorder.special((PonderSceneBuilder) (Object) this);
        if (recording != null) {
            cir.setReturnValue(recording);
        }
    }
}
