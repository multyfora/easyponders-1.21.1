package net.multyfora.easyponders.ponder.importer;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.ponder.api.element.AnimatedSceneElement;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.MinecartElement;
import net.createmod.ponder.api.element.ParrotElement;
import net.createmod.ponder.api.element.ParrotPose;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

public final class RecordingSpecial extends CreateSceneBuilder.SpecialInstructions {
    private final ImportRecorder rec;

    RecordingSpecial(RecordingBuilder outer, ImportRecorder rec) {
        outer.super();
        this.rec = rec;
    }

    @Override
    public ElementLink<ParrotElement> createBirb(Vec3 location, Supplier<? extends ParrotPose> pose) {
        return rec.get("special.createBirb", "birb", () -> super.createBirb(location, pose), location, pose);
    }

    @Override
    public void changeBirbPose(ElementLink<ParrotElement> birb, Supplier<? extends ParrotPose> pose) {
        rec.run("special.changeBirbPose", () -> super.changeBirbPose(birb, pose), birb, pose);
    }

    @Override
    public void movePointOfInterest(Vec3 location) {
        rec.run("special.movePointOfInterest", () -> super.movePointOfInterest(location), location);
    }

    @Override
    public void movePointOfInterest(BlockPos location) {
        rec.run("special.movePointOfInterest", () -> super.movePointOfInterest(location),
                Vec3.atCenterOf(location));
    }

    @Override
    public void rotateParrot(ElementLink<ParrotElement> link, double x, double y, double z, int duration) {
        rec.run("special.rotateParrot", () -> super.rotateParrot(link, x, y, z, duration), link, x, y, z, duration);
    }

    @Override
    public void moveParrot(ElementLink<ParrotElement> link, Vec3 offset, int duration) {
        rec.run("special.moveParrot", () -> super.moveParrot(link, offset, duration), link, offset, duration);
    }

    @Override
    public ElementLink<MinecartElement> createCart(Vec3 location, float angle,
            MinecartElement.MinecartConstructor type) {
        return rec.get("special.createCart", "cart", () -> super.createCart(location, angle, type),
                location, angle, type);
    }

    @Override
    public void rotateCart(ElementLink<MinecartElement> link, float yRotation, int duration) {
        rec.run("special.rotateCart", () -> super.rotateCart(link, yRotation, duration), link, yRotation, duration);
    }

    @Override
    public void moveCart(ElementLink<MinecartElement> link, Vec3 offset, int duration) {
        rec.run("special.moveCart", () -> super.moveCart(link, offset, duration), link, offset, duration);
    }

    @Override
    public <T extends AnimatedSceneElement> void hideElement(ElementLink<T> link, Direction direction) {
        rec.run("special.hideElement", () -> super.hideElement(link, direction), link, direction);
    }

    @Override
    public ElementLink<ParrotElement> birbOnTurntable(BlockPos pos) {
        return rec.get("create.birbOnTurntable", "birb", () -> super.birbOnTurntable(pos), pos);
    }

    @Override
    public ElementLink<ParrotElement> birbOnSpinnyShaft(BlockPos pos) {
        return rec.get("create.birbOnSpinnyShaft", "birb", () -> super.birbOnSpinnyShaft(pos), pos);
    }

    @Override
    public void conductorBirb(ElementLink<ParrotElement> birb, boolean conductor) {
        rec.run("create.conductorBirb", () -> super.conductorBirb(birb, conductor), birb, conductor);
    }
}
