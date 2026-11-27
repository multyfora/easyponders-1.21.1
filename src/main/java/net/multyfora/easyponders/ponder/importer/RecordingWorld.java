package net.multyfora.easyponders.ponder.importer;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.trains.signal.SignalBlockEntity;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import com.simibubi.create.foundation.ponder.element.BeltItemElement;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;

public final class RecordingWorld extends CreateSceneBuilder.WorldInstructions {
    private final ImportRecorder rec;

    RecordingWorld(RecordingBuilder outer, ImportRecorder rec) {
        outer.super();
        this.rec = rec;
    }

    @Override
    public void incrementBlockBreakingProgress(BlockPos pos) {
        rec.run("world.incrementBlockBreakingProgress", () -> super.incrementBlockBreakingProgress(pos), pos);
    }

    @Override
    public void showSection(Selection selection, Direction direction) {
        rec.run("world.showSection", () -> super.showSection(selection, direction), selection, direction);
    }

    @Override
    public void showSectionAndMerge(Selection selection, Direction direction, ElementLink<WorldSectionElement> link) {
        rec.run("world.showSectionAndMerge", () -> super.showSectionAndMerge(selection, direction, link),
                selection, direction, link);
    }

    @Override
    public void glueBlockOnto(BlockPos pos, Direction direction, ElementLink<WorldSectionElement> link) {
        rec.run("world.glueBlockOnto", () -> super.glueBlockOnto(pos, direction, link), pos, direction, link);
    }

    @Override
    public ElementLink<WorldSectionElement> showIndependentSection(Selection selection, Direction direction) {
        return rec.get("world.showIndependentSection", "section",
                () -> super.showIndependentSection(selection, direction), selection, direction);
    }

    @Override
    public ElementLink<WorldSectionElement> showIndependentSectionImmediately(Selection selection) {
        return rec.get("world.showIndependentSectionImmediately", "section",
                () -> super.showIndependentSectionImmediately(selection), selection);
    }

    @Override
    public void hideSection(Selection selection, Direction direction) {
        rec.run("world.hideSection", () -> super.hideSection(selection, direction), selection, direction);
    }

    @Override
    public void hideIndependentSection(ElementLink<WorldSectionElement> link, Direction direction) {
        rec.run("world.hideIndependentSection", () -> super.hideIndependentSection(link, direction), link, direction);
    }

    @Override
    public void restoreBlocks(Selection selection) {
        rec.run("world.restoreBlocks", () -> super.restoreBlocks(selection), selection);
    }

    @Override
    public ElementLink<WorldSectionElement> makeSectionIndependent(Selection selection) {
        return rec.get("world.makeSectionIndependent", "section",
                () -> super.makeSectionIndependent(selection), selection);
    }

    @Override
    public void rotateSection(ElementLink<WorldSectionElement> link, double x, double y, double z, int duration) {
        rec.run("world.rotateSection", () -> super.rotateSection(link, x, y, z, duration), link, x, y, z, duration);
    }

    @Override
    public void configureCenterOfRotation(ElementLink<WorldSectionElement> link, Vec3 anchor) {
        rec.run("world.configureCenterOfRotation", () -> super.configureCenterOfRotation(link, anchor), link, anchor);
    }

    @Override
    public void configureStabilization(ElementLink<WorldSectionElement> link, Vec3 anchor) {
        rec.run("world.configureStabilization", () -> super.configureStabilization(link, anchor), link, anchor);
    }

    @Override
    public void moveSection(ElementLink<WorldSectionElement> link, Vec3 offset, int duration) {
        rec.run("world.moveSection", () -> super.moveSection(link, offset, duration), link, offset, duration);
    }

    @Override
    public void setBlocks(Selection selection, BlockState state, boolean particles) {
        rec.run("world.setBlocks", () -> super.setBlocks(selection, state, particles), selection, state, particles);
    }

    @Override
    public void destroyBlock(BlockPos pos) {
        rec.run("world.destroyBlock", () -> super.destroyBlock(pos), pos);
    }

    @Override
    public void setBlock(BlockPos pos, BlockState state, boolean particles) {
        rec.run("world.setBlock", () -> super.setBlock(pos, state, particles), pos, state, particles);
    }

    @Override
    public void replaceBlocks(Selection selection, BlockState state, boolean particles) {
        rec.run("world.replaceBlocks", () -> super.replaceBlocks(selection, state, particles),
                selection, state, particles);
    }

    @Override
    public void modifyBlock(BlockPos pos, UnaryOperator<BlockState> func, boolean particles) {
        rec.run("world.modifyBlock", () -> super.modifyBlock(pos, func, particles), pos, func, particles);
    }

    @Override
    public void cycleBlockProperty(BlockPos pos, Property<?> property) {
        rec.run("world.cycleBlockProperty", () -> super.cycleBlockProperty(pos, property), pos, property);
    }

    @Override
    public void modifyBlocks(Selection selection, UnaryOperator<BlockState> func, boolean particles) {
        rec.run("world.modifyBlocks", () -> super.modifyBlocks(selection, func, particles),
                selection, func, particles);
    }

    @Override
    public void toggleRedstonePower(Selection selection) {
        rec.run("world.toggleRedstonePower", () -> super.toggleRedstonePower(selection), selection);
    }

    @Override
    public <T extends Entity> void modifyEntities(Class<T> type, Consumer<T> callback) {
        rec.run("world.modifyEntities", () -> super.modifyEntities(type, callback), type, callback);
    }

    @Override
    public <T extends Entity> void modifyEntitiesInside(Class<T> type, Selection area, Consumer<T> callback) {
        rec.run("world.modifyEntitiesInside", () -> super.modifyEntitiesInside(type, area, callback),
                type, area, callback);
    }

    @Override
    public void modifyEntity(ElementLink<EntityElement> link, Consumer<Entity> callback) {
        rec.run("world.modifyEntity", () -> super.modifyEntity(link, callback), link, callback);
    }

    @Override
    public ElementLink<EntityElement> createEntity(Function<Level, Entity> factory) {
        return rec.get("world.createEntity", "entity", () -> super.createEntity(factory), factory);
    }

    @Override
    public ElementLink<EntityElement> createItemEntity(Vec3 location, Vec3 motion, ItemStack stack) {
        return rec.get("world.createItemEntity", "entity",
                () -> super.createItemEntity(location, motion, stack), location, motion, stack);
    }

    @Override
    public void modifyBlockEntityNBT(Selection selection, Class<? extends BlockEntity> type,
            Consumer<CompoundTag> consumer) {
        rec.run("world.modifyBlockEntityNBT", () -> super.modifyBlockEntityNBT(selection, type, consumer),
                selection, type, consumer, false);
    }

    @Override
    public void modifyBlockEntityNBT(Selection selection, Class<? extends BlockEntity> type,
            Consumer<CompoundTag> consumer, boolean redraw) {
        rec.run("world.modifyBlockEntityNBT", () -> super.modifyBlockEntityNBT(selection, type, consumer, redraw),
                selection, type, consumer, redraw);
    }

    @Override
    public <T extends BlockEntity> void modifyBlockEntity(BlockPos pos, Class<T> type, Consumer<T> consumer) {
        rec.run("world.modifyBlockEntity", () -> super.modifyBlockEntity(pos, type, consumer), pos, type, consumer);
    }

    @Override
    public void rotateBearing(BlockPos pos, float angle, int duration) {
        rec.run("create.rotateBearing", () -> super.rotateBearing(pos, angle, duration), pos, angle, duration);
    }

    @Override
    public void movePulley(BlockPos pos, float distance, int duration) {
        rec.run("create.movePulley", () -> super.movePulley(pos, distance, duration), pos, distance, duration);
    }

    @Override
    public void animateBogey(BlockPos pos, float distance, int duration) {
        rec.run("create.animateBogey", () -> super.animateBogey(pos, distance, duration), pos, distance, duration);
    }

    @Override
    public void moveDeployer(BlockPos pos, float distance, int duration) {
        rec.run("create.moveDeployer", () -> super.moveDeployer(pos, distance, duration), pos, distance, duration);
    }

    @Override
    public void createItemOnBeltLike(BlockPos pos, Direction side, ItemStack stack) {
        rec.run("create.createItemOnBeltLike", () -> super.createItemOnBeltLike(pos, side, stack), pos, side, stack);
    }

    @Override
    public ElementLink<BeltItemElement> createItemOnBelt(BlockPos pos, Direction side, ItemStack stack) {
        return rec.get("create.createItemOnBelt", "beltItem",
                () -> super.createItemOnBelt(pos, side, stack), pos, side, stack);
    }

    @Override
    public void removeItemsFromBelt(BlockPos pos) {
        rec.run("create.removeItemsFromBelt", () -> super.removeItemsFromBelt(pos), pos);
    }

    @Override
    public void stallBeltItem(ElementLink<BeltItemElement> link, boolean stalled) {
        rec.run("create.stallBeltItem", () -> super.stallBeltItem(link, stalled), link, stalled);
    }

    @Override
    public void changeBeltItemTo(ElementLink<BeltItemElement> link, ItemStack stack) {
        rec.run("create.changeBeltItemTo", () -> super.changeBeltItemTo(link, stack), link, stack);
    }

    @Override
    public void setKineticSpeed(Selection selection, float speed) {
        rec.run("create.setKineticSpeed", () -> super.setKineticSpeed(selection, speed), selection, speed);
    }

    @Override
    public void multiplyKineticSpeed(Selection selection, float factor) {
        rec.run("create.multiplyKineticSpeed", () -> super.multiplyKineticSpeed(selection, factor),
                selection, factor);
    }

    @Override
    public void modifyKineticSpeed(Selection selection, UnaryOperator<Float> func) {
        rec.run("create.modifyKineticSpeed", () -> super.modifyKineticSpeed(selection, func), selection, func);
    }

    @Override
    public void propagatePipeChange(BlockPos pos) {
        rec.run("create.propagatePipeChange", () -> super.propagatePipeChange(pos), pos);
    }

    @Override
    public void setFilterData(Selection selection, Class<? extends BlockEntity> type, ItemStack stack) {
        rec.run("create.setFilterData", () -> super.setFilterData(selection, type, stack), selection, type, stack);
    }

    @Override
    public void instructArm(BlockPos pos, ArmBlockEntity.Phase phase, ItemStack stack, int targetPoint) {
        rec.run("create.instructArm", () -> super.instructArm(pos, phase, stack, targetPoint),
                pos, phase, stack, targetPoint);
    }

    @Override
    public void flapFunnel(BlockPos pos, boolean outward) {
        rec.run("create.flapFunnel", () -> super.flapFunnel(pos, outward), pos, outward);
    }

    @Override
    public void setCraftingResult(BlockPos pos, ItemStack stack) {
        rec.run("create.setCraftingResult", () -> super.setCraftingResult(pos, stack), pos, stack);
    }

    @Override
    public void connectCrafterInvs(BlockPos pos, BlockPos other) {
        rec.run("create.connectCrafterInvs", () -> super.connectCrafterInvs(pos, other), pos, other);
    }

    @Override
    public void toggleControls(BlockPos pos) {
        rec.run("create.toggleControls", () -> super.toggleControls(pos), pos);
    }

    @Override
    public void animateTrainStation(BlockPos pos, boolean trainPresent) {
        rec.run("create.animateTrainStation", () -> super.animateTrainStation(pos, trainPresent), pos, trainPresent);
    }

    @Override
    public void conductorBlaze(BlockPos pos, boolean conductor) {
        rec.run("create.conductorBlaze", () -> super.conductorBlaze(pos, conductor), pos, conductor);
    }

    @Override
    public void changeSignalState(BlockPos pos, SignalBlockEntity.SignalState state) {
        rec.run("create.changeSignalState", () -> super.changeSignalState(pos, state), pos, state);
    }

    @Override
    public void setDisplayBoardText(BlockPos pos, int line, Component text) {
        rec.run("create.setDisplayBoardText", () -> super.setDisplayBoardText(pos, line, text), pos, line, text);
    }

    @Override
    public void dyeDisplayBoard(BlockPos pos, int line, DyeColor color) {
        rec.run("create.dyeDisplayBoard", () -> super.dyeDisplayBoard(pos, line, color), pos, line, color);
    }

    @Override
    public void flashDisplayLink(BlockPos pos) {
        rec.run("create.flashDisplayLink", () -> super.flashDisplayLink(pos), pos);
    }
}
