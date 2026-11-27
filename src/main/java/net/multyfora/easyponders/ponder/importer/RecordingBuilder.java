package net.multyfora.easyponders.ponder.importer;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.foundation.instruction.PonderInstruction;

final class RecordingBuilder extends CreateSceneBuilder {
    private final SceneBuilder target;
    private final ImportRecorder rec;

    RecordingBuilder(SceneBuilder target, ImportRecorder rec) {
        super(target);
        this.target = target;
        this.rec = rec;
    }

    @Override
    public void addInstruction(PonderInstruction instruction) {
        rec.claim(instruction);
        target.addInstruction(instruction);
    }
}
