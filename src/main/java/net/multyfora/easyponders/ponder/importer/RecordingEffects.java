package net.multyfora.easyponders.ponder.importer;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.ponder.api.ParticleEmitter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.phys.Vec3;

public final class RecordingEffects extends CreateSceneBuilder.EffectInstructions {
    private final ImportRecorder rec;

    RecordingEffects(RecordingBuilder outer, ImportRecorder rec) {
        outer.super();
        this.rec = rec;
    }

    @Override
    public void emitParticles(Vec3 location, ParticleEmitter emitter, float amount, int cycles) {
        rec.run("effects.emitParticles", () -> super.emitParticles(location, emitter, amount, cycles),
                location, emitter, amount, cycles);
    }

    @Override
    public <T extends ParticleOptions> ParticleEmitter simpleParticleEmitter(T data, Vec3 motion) {
        ParticleEmitter emitter = super.simpleParticleEmitter(data, motion);
        rec.emitter(emitter, false, data, motion);
        return emitter;
    }

    @Override
    public <T extends ParticleOptions> ParticleEmitter particleEmitterWithinBlockSpace(T data, Vec3 motion) {
        ParticleEmitter emitter = super.particleEmitterWithinBlockSpace(data, motion);
        rec.emitter(emitter, true, data, motion);
        return emitter;
    }

    @Override
    public void indicateRedstone(BlockPos pos) {
        rec.run("effects.indicateRedstone", () -> super.indicateRedstone(pos), pos);
    }

    @Override
    public void indicateSuccess(BlockPos pos) {
        rec.run("effects.indicateSuccess", () -> super.indicateSuccess(pos), pos);
    }

    @Override
    public void createRedstoneParticles(BlockPos pos, int color, int amount) {
        rec.run("effects.createRedstoneParticles", () -> super.createRedstoneParticles(pos, color, amount),
                pos, color, amount);
    }

    @Override
    public void superGlue(BlockPos pos, Direction side, boolean fullBlock) {
        rec.run("create.superGlue", () -> super.superGlue(pos, side, fullBlock), pos, side, fullBlock);
    }

    @Override
    public void rotationSpeedIndicator(BlockPos pos) {
        rec.run("create.rotationSpeedIndicator", () -> super.rotationSpeedIndicator(pos), pos);
    }

    @Override
    public void rotationDirectionIndicator(BlockPos pos) {
        rec.run("create.rotationDirectionIndicator", () -> super.rotationDirectionIndicator(pos), pos);
    }
}
