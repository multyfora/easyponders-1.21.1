package net.multyfora.easyponders.ponder.importer;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.InputElementBuilder;
import net.createmod.ponder.api.element.TextElementBuilder;
import net.createmod.ponder.api.scene.Selection;
import net.createmod.ponder.foundation.PonderSceneBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class RecordingOverlay extends PonderSceneBuilder.PonderOverlayInstructions {
    private final ImportRecorder rec;

    RecordingOverlay(RecordingBuilder outer, ImportRecorder rec) {
        outer.super();
        this.rec = rec;
    }

    @Override
    public TextElementBuilder showText(int duration) {
        return rec.get("overlay.showText", () -> super.showText(duration), duration);
    }

    @Override
    public TextElementBuilder showOutlineWithText(Selection selection, int duration) {
        return rec.get("overlay.showOutlineWithText", () -> super.showOutlineWithText(selection, duration),
                selection, duration);
    }

    @Override
    public InputElementBuilder showControls(Vec3 location, Pointing direction, int duration) {
        return rec.get("overlay.showControls", () -> super.showControls(location, direction, duration),
                location, direction, duration);
    }

    @Override
    public void chaseBoundingBoxOutline(PonderPalette color, Object slot, AABB box, int duration) {
        rec.run("overlay.chaseBoundingBoxOutline", () -> super.chaseBoundingBoxOutline(color, slot, box, duration),
                color, slot, box, duration);
    }

    @Override
    public void showCenteredScrollInput(BlockPos pos, Direction side, int duration) {
        rec.run("overlay.showCenteredScrollInput", () -> super.showCenteredScrollInput(pos, side, duration),
                pos, side, duration);
    }

    @Override
    public void showScrollInput(Vec3 location, Direction side, int duration) {
        rec.run("overlay.showScrollInput", () -> super.showScrollInput(location, side, duration),
                location, side, duration);
    }

    @Override
    public void showRepeaterScrollInput(BlockPos pos, int duration) {
        rec.run("overlay.showRepeaterScrollInput", () -> super.showRepeaterScrollInput(pos, duration), pos, duration);
    }

    @Override
    public void showFilterSlotInput(Vec3 location, int duration) {
        rec.run("overlay.showFilterSlotInput", () -> super.showFilterSlotInput(location, duration),
                location, null, duration);
    }

    @Override
    public void showFilterSlotInput(Vec3 location, Direction side, int duration) {
        rec.run("overlay.showFilterSlotInput", () -> super.showFilterSlotInput(location, side, duration),
                location, side, duration);
    }

    @Override
    public void showLine(PonderPalette color, Vec3 start, Vec3 end, int duration) {
        rec.run("overlay.showLine", () -> super.showLine(color, start, end, duration),
                color, start, end, duration, false);
    }

    @Override
    public void showBigLine(PonderPalette color, Vec3 start, Vec3 end, int duration) {
        rec.run("overlay.showLine", () -> super.showBigLine(color, start, end, duration),
                color, start, end, duration, true);
    }

    @Override
    public void showOutline(PonderPalette color, Object slot, Selection selection, int duration) {
        rec.run("overlay.showOutline", () -> super.showOutline(color, slot, selection, duration),
                color, slot, selection, duration);
    }
}
