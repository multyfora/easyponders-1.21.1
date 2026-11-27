package net.multyfora.easyponders.mixin;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.multyfora.easyponders.ponder.importer.ImportRecorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CreateSceneBuilder.class, remap = false)
public abstract class CreateSceneBuilderMixin {
    @Inject(method = "world()Lcom/simibubi/create/foundation/ponder/CreateSceneBuilder$WorldInstructions;",
            at = @At("HEAD"), cancellable = true)
    private void easyponders$world(CallbackInfoReturnable<CreateSceneBuilder.WorldInstructions> cir) {
        CreateSceneBuilder.WorldInstructions recording = ImportRecorder.world((CreateSceneBuilder) (Object) this);
        if (recording != null) {
            cir.setReturnValue(recording);
        }
    }

    @Inject(method = "effects()Lcom/simibubi/create/foundation/ponder/CreateSceneBuilder$EffectInstructions;",
            at = @At("HEAD"), cancellable = true)
    private void easyponders$effects(CallbackInfoReturnable<CreateSceneBuilder.EffectInstructions> cir) {
        CreateSceneBuilder.EffectInstructions recording = ImportRecorder.effects((CreateSceneBuilder) (Object) this);
        if (recording != null) {
            cir.setReturnValue(recording);
        }
    }

    @Inject(method = "special()Lcom/simibubi/create/foundation/ponder/CreateSceneBuilder$SpecialInstructions;",
            at = @At("HEAD"), cancellable = true)
    private void easyponders$special(CallbackInfoReturnable<CreateSceneBuilder.SpecialInstructions> cir) {
        CreateSceneBuilder.SpecialInstructions recording = ImportRecorder.special((CreateSceneBuilder) (Object) this);
        if (recording != null) {
            cir.setReturnValue(recording);
        }
    }
}
