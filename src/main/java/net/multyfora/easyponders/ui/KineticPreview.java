package net.multyfora.easyponders.ui;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.Collection;

public final class KineticPreview {
    static final float[] SPEEDS_RPM = {0f, 8f, 24f, 64f};

    private int index;

    public int index() {
        return index;
    }

    public void setIndex(int index) {
        this.index = Math.max(0, Math.min(SPEEDS_RPM.length - 1, index));
    }

    public int cycle() {
        setIndex((index + 1) % SPEEDS_RPM.length);
        return index;
    }

    public float speed() {
        return SPEEDS_RPM[index];
    }

    public boolean stopped() {
        return index == 0;
    }

    public String label() {
        return stopped() ? "off" : trim(SPEEDS_RPM[index]) + " rpm";
    }

    public void apply(Level world, Collection<BlockPos> positions) {
        if (world == null) {
            return;
        }
        float speed = speed();
        for (BlockPos pos : positions) {
            if (world.getBlockEntity(pos) instanceof KineticBlockEntity kinetic) {
                kinetic.setSpeed(speed);
                if (kinetic instanceof MechanicalMixerBlockEntity mixer) {
                    mixer.running = !stopped();
                }
            }
        }
    }

    public void tick(Level world, Collection<BlockPos> positions) {
        if (world == null || stopped()) {
            return;
        }
        for (BlockPos pos : positions) {
            if (world.getBlockEntity(pos) instanceof MechanicalMixerBlockEntity mixer && mixer.running) {
                mixer.runningTicks++;
            }
        }
    }

    private static String trim(float value) {
        return value == Math.round(value)
                ? Integer.toString(Math.round(value))
                : Float.toString(value);
    }
}
