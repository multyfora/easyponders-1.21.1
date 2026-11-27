package net.multyfora.easyponders.ponder.importer;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ParrotPose;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.api.scene.Selection;
import net.createmod.ponder.enums.PonderGuiTextures;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.instruction.BlockEntityDataInstruction;
import net.createmod.ponder.foundation.instruction.DelayInstruction;
import net.createmod.ponder.foundation.instruction.DisplayWorldSectionInstruction;
import net.createmod.ponder.foundation.instruction.KeyframeInstruction;
import net.createmod.ponder.foundation.instruction.MarkAsFinishedInstruction;
import net.createmod.ponder.foundation.instruction.PonderInstruction;
import net.createmod.ponder.foundation.instruction.ReplaceBlocksInstruction;
import net.createmod.ponder.foundation.instruction.RotateSceneInstruction;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.entity.vehicle.MinecartCommandBlock;
import net.minecraft.world.entity.vehicle.MinecartFurnace;
import net.minecraft.world.entity.vehicle.MinecartHopper;
import net.minecraft.world.entity.vehicle.MinecartSpawner;
import net.minecraft.world.entity.vehicle.MinecartTNT;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.multyfora.easyponders.EasyPonders;
import net.multyfora.easyponders.ponder.InstructionRegistry;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.SelectionDef;
import net.multyfora.easyponders.ponder.Step;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

final class SceneConverter {
    private final ImportRecorder rec;
    private final PonderScene scene;
    private final PonderLevel level;
    private final String sourceKey;
    private final ProjectModel.SceneDef out;
    private final Map<SelectionRecipe, String> selectionNames = new HashMap<>();
    private final Set<String> takenNames = new HashSet<>();
    private final Map<Object, String> slotNames = new IdentityHashMap<>();
    private int groupCounter;
    private int slotCounter;
    private Step lastText;
    private int lastTextEnd = -1;
    int replayed;
    int converted;

    SceneConverter(ImportRecorder rec, String sourceKey, ProjectModel.SceneDef out) {
        this.rec = rec;
        this.scene = rec.scene;
        this.level = rec.scene.getWorld();
        this.sourceKey = sourceKey;
        this.out = out;
        takenNames.add(ProjectModel.SceneDef.BASE);
    }

    void convert() {
        Set<ImportRecorder.Call> done = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (int k = 0; k < rec.schedule.size(); k++) {
            ImportRecorder.Call call = rec.owners.get(rec.schedule.get(k));
            if (call == null) {
                uncovered(k);
            } else if (done.add(call)) {
                place(call);
            }
        }
    }

    private void place(ImportRecorder.Call call) {
        List<Integer> indices = indicesOf(call);
        boolean ok;
        try {
            ok = convertCall(call, indices);
        } catch (RuntimeException e) {
            EasyPonders.LOGGER.debug("EasyPonders: import could not convert {}", call.method, e);
            ok = false;
        }
        if (ok) {
            converted++;
        } else {
            String produced = call.result == null ? null : rec.linkNames.get(call.result);
            int runStart = -1;
            int previous = -2;
            for (int index : indices) {
                if (index != previous + 1) {
                    if (runStart >= 0) {
                        replay(runStart, previous + 1, call.method, produced);
                        produced = null;
                    }
                    runStart = index;
                }
                previous = index;
            }
            if (runStart >= 0) {
                replay(runStart, previous + 1, call.method, produced);
            }
        }
        for (PonderInstruction instruction : call.instructions) {
            simulate(instruction);
        }
    }

    private List<Integer> indicesOf(ImportRecorder.Call call) {
        List<Integer> indices = new ArrayList<>();
        for (int k = 0; k < rec.schedule.size(); k++) {
            if (rec.owners.get(rec.schedule.get(k)) == call) {
                indices.add(k);
            }
        }
        return indices;
    }

    private void uncovered(int index) {
        PonderInstruction instruction = rec.schedule.get(index);
        if (!decode(index, instruction)) {
            replay(index, index + 1, instruction.getClass().getSimpleName(), null);
        } else {
            converted++;
        }
        simulate(instruction);
    }

    private boolean decode(int index, PonderInstruction instruction) {
        if (instruction instanceof DelayInstruction delay) {
            int ticks = Reflect.totalTicks(delay);
            if (ticks <= 0) {
                return false;
            }
            Step idle = Step.idle(ticks);
            emit(idle);
            return true;
        }
        if (instruction == KeyframeInstruction.DELAYED) {
            if (lastText != null && index == lastTextEnd) {
                if (InstructionRegistry.OVERLAY_OUTLINE.equals(lastText.type)) {
                    lastText.params.addProperty("keyframe", true);
                }
                lastText.keyframe = true;
                lastText = null;
                return true;
            }
            emit(new Step(InstructionRegistry.SCENE_LAZY_KEYFRAME));
            return true;
        }
        if (instruction == KeyframeInstruction.IMMEDIATE) {
            emit(new Step(InstructionRegistry.SCENE_KEYFRAME));
            return true;
        }
        if (instruction instanceof MarkAsFinishedInstruction) {
            emit(new Step(InstructionRegistry.SCENE_MARK_FINISHED));
            return true;
        }
        if (instruction instanceof RotateSceneInstruction rotate) {
            Float x = Reflect.get(rotate, "xRot", Float.class);
            Float y = Reflect.get(rotate, "yRot", Float.class);
            Boolean relative = Reflect.get(rotate, "relative", Boolean.class);
            if (x == null || y == null || relative == null) {
                return false;
            }
            Step step;
            if (x == 0f && relative) {
                step = new Step(InstructionRegistry.SCENE_ROTATE_CAMERA_Y);
                step.params.addProperty("degrees", round(y));
            } else {
                step = new Step(InstructionRegistry.SCENE_ROTATE_CAMERA);
                step.params.addProperty("x", round(x));
                step.params.addProperty("y", round(y));
                step.params.addProperty("relative", relative);
            }
            emit(step);
            return true;
        }
        if (instruction instanceof DisplayWorldSectionInstruction display) {
            return decodeBaseSection(display);
        }
        if (instruction instanceof net.createmod.ponder.foundation.instruction.TextInstruction text) {
            return decodeText(index, text);
        }
        return false;
    }

    private boolean decodeBaseSection(DisplayWorldSectionInstruction display) {
        if (Reflect.totalTicks(display) != 15 || Reflect.get(display, "glue") != null) {
            return false;
        }
        Object merge = Reflect.get(display, "mergeOnto");
        if (!(merge instanceof Supplier<?> supplier)) {
            return false;
        }
        Object target;
        try {
            target = supplier.get();
        } catch (RuntimeException e) {
            return false;
        }
        if (target != scene.getBaseWorldSection()) {
            return false;
        }
        Selection selection = Reflect.get(display, "initialSelection", Selection.class);
        Direction direction = Reflect.get(display, "fadeInFrom", Direction.class);
        if (selection == null) {
            return false;
        }
        SelectionRecipe recipe = SelectionRecipe.of(selection);
        int x = scene.getBasePlateOffsetX();
        int z = scene.getBasePlateOffsetZ();
        int size = scene.getBasePlateSize();
        if (direction == Direction.UP && recipe.equals(SelectionRecipe.fromTo(x, 0, z, x + size - 1, 0, z + size - 1))) {
            emit(new Step(InstructionRegistry.SCENE_SHOW_BASE_PLATE));
            return true;
        }
        Step step = new Step(InstructionRegistry.WORLD_SHOW_SECTION);
        step.params.addProperty("selection", selection(recipe));
        step.params.addProperty("direction", direction == null ? "UP" : direction.name());
        emit(step);
        return true;
    }

    private void replay(int from, int to, String label, String produced) {
        if (from >= to) {
            return;
        }
        Step step = new Step(InstructionRegistry.CUSTOM_IMPORTED);
        step.params.addProperty("source", sourceKey);
        step.params.addProperty("from", from);
        step.params.addProperty("to", to);
        step.params.addProperty("label", label);
        step.params.addProperty("check", rec.schedule.get(from).getClass().getName());
        if (produced != null) {
            step.params.addProperty("link", produced);
        }
        emit(step);
        replayed++;
    }

    private void emit(Step step) {
        out.steps.add(step);
    }

    @SuppressWarnings("unchecked")
    private boolean convertCall(ImportRecorder.Call call, List<Integer> indices) {
        Object[] a = call.args;
        switch (call.method) {
            case "world.incrementBlockBreakingProgress" -> emit(withPos(InstructionRegistry.WORLD_BREAK_PROGRESS, a[0]));
            case "world.showSection" -> {
                Step step = new Step(InstructionRegistry.WORLD_SHOW_SECTION);
                step.params.addProperty("selection", selection(a[0]));
                step.params.addProperty("direction", direction(a[1]));
                emit(step);
            }
            case "world.showSectionAndMerge" -> {
                String target = link(a[2]);
                if (target == null) {
                    return false;
                }
                Step step = new Step(InstructionRegistry.WORLD_SHOW_SECTION_AND_MERGE);
                step.params.addProperty("selection", selection(a[0]));
                step.params.addProperty("direction", direction(a[1]));
                step.params.addProperty("target", target);
                emit(step);
            }
            case "world.glueBlockOnto" -> {
                String target = link(a[2]);
                if (target == null) {
                    return false;
                }
                Step step = withPos(InstructionRegistry.WORLD_GLUE_BLOCK_ONTO, a[0]);
                step.params.addProperty("direction", direction(a[1]));
                step.params.addProperty("target", target);
                emit(step);
            }
            case "world.showIndependentSection" -> {
                Step step = new Step(InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION);
                step.params.addProperty("selection", selection(a[0]));
                step.params.addProperty("direction", direction(a[1]));
                return produces(step, call);
            }
            case "world.showIndependentSectionImmediately" -> {
                Step step = new Step(InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION_IMMEDIATELY);
                step.params.addProperty("selection", selection(a[0]));
                return produces(step, call);
            }
            case "world.makeSectionIndependent" -> {
                Step step = new Step(InstructionRegistry.WORLD_MAKE_SECTION_INDEPENDENT);
                step.params.addProperty("selection", selection(a[0]));
                return produces(step, call);
            }
            case "world.hideSection" -> {
                Step step = new Step(InstructionRegistry.WORLD_HIDE_SECTION);
                step.params.addProperty("selection", selection(a[0]));
                step.params.addProperty("direction", direction(a[1]));
                emit(step);
            }
            case "world.hideIndependentSection" -> {
                return consumes(InstructionRegistry.WORLD_HIDE_INDEPENDENT_SECTION, a[0],
                        step -> step.params.addProperty("direction", direction(a[1])));
            }
            case "world.restoreBlocks" -> emit(withSelection(InstructionRegistry.WORLD_RESTORE_BLOCKS, a[0]));
            case "world.rotateSection" -> {
                return consumes(InstructionRegistry.WORLD_ROTATE_SECTION, a[0], step -> {
                    step.params.addProperty("rx", round(num(a[1])));
                    step.params.addProperty("ry", round(num(a[2])));
                    step.params.addProperty("rz", round(num(a[3])));
                    animated(step, a[4]);
                });
            }
            case "world.configureCenterOfRotation", "world.configureStabilization" -> {
                String type = call.method.endsWith("CenterOfRotation")
                        ? InstructionRegistry.WORLD_CONFIGURE_CENTER_OF_ROTATION
                        : InstructionRegistry.WORLD_CONFIGURE_STABILIZATION;
                return consumes(type, a[0], step -> step.params.add("anchor", vec((Vec3) a[1])));
            }
            case "world.moveSection" -> {
                return consumes(InstructionRegistry.WORLD_MOVE_SECTION, a[0], step -> {
                    step.params.add("offset", vec((Vec3) a[1]));
                    animated(step, a[2]);
                });
            }
            case "world.setBlocks", "world.replaceBlocks" -> {
                Step step = withSelection(call.method.equals("world.setBlocks")
                        ? InstructionRegistry.WORLD_SET_BLOCKS : InstructionRegistry.WORLD_REPLACE_BLOCKS, a[0]);
                step.params.addProperty("block", state((BlockState) a[1]));
                step.params.addProperty("particles", (Boolean) a[2]);
                emit(step);
            }
            case "world.destroyBlock" -> emit(withPos(InstructionRegistry.WORLD_DESTROY_BLOCK, a[0]));
            case "world.setBlock" -> {
                Step step = withPos(InstructionRegistry.WORLD_SET_BLOCK, a[0]);
                step.params.addProperty("block", state((BlockState) a[1]));
                step.params.addProperty("particles", (Boolean) a[2]);
                emit(step);
            }
            case "world.modifyBlock" -> {
                BlockPos pos = (BlockPos) a[0];
                return modifyBlocks(List.of(pos), (UnaryOperator<BlockState>) a[1], (Boolean) a[2],
                        null, pos);
            }
            case "world.modifyBlocks" -> {
                return modifyBlocks(positions(a[0]), (UnaryOperator<BlockState>) a[1], (Boolean) a[2],
                        a[0], null);
            }
            case "world.cycleBlockProperty" -> {
                Step step = withPos(InstructionRegistry.WORLD_CYCLE_BLOCK_PROPERTY, a[0]);
                step.params.addProperty("property", ((Property<?>) a[1]).getName());
                emit(step);
            }
            case "world.toggleRedstonePower" -> emit(withSelection(InstructionRegistry.WORLD_TOGGLE_REDSTONE, a[0]));
            case "world.createItemEntity" -> {
                ItemStack stack = (ItemStack) a[2];
                if (stack == null || stack.isEmpty()) {
                    return false;
                }
                Step step = new Step(InstructionRegistry.WORLD_CREATE_ITEM_ENTITY);
                step.params.add("pos", vec((Vec3) a[0]));
                step.params.add("motion", vec((Vec3) a[1]));
                step.params.addProperty("item", item(stack));
                return produces(step, call);
            }
            case "world.createEntity" -> {
                return createEntity(call, (Function<Level, Entity>) a[0]);
            }
            case "world.modifyBlockEntityNBT" -> {
                return modifyBlockEntityNbt(a[0], (Class<? extends BlockEntity>) a[1],
                        (Consumer<CompoundTag>) a[2], (Boolean) a[3]);
            }
            case "world.modifyBlockEntity" -> {
                return modifyBlockEntity((BlockPos) a[0], (Class<? extends BlockEntity>) a[1],
                        (Consumer<BlockEntity>) a[2]);
            }
            case "create.rotateBearing", "create.movePulley", "create.animateBogey", "create.moveDeployer" -> {
                String type = switch (call.method) {
                    case "create.rotateBearing" -> InstructionRegistry.CREATE_ROTATE_BEARING;
                    case "create.movePulley" -> InstructionRegistry.CREATE_MOVE_PULLEY;
                    case "create.animateBogey" -> InstructionRegistry.CREATE_ANIMATE_BOGEY;
                    default -> InstructionRegistry.CREATE_MOVE_DEPLOYER;
                };
                Step step = withPos(type, a[0]);
                step.params.addProperty(call.method.equals("create.rotateBearing") ? "angle" : "distance",
                        round(num(a[1])));
                animated(step, a[2]);
                emit(step);
            }
            case "create.createItemOnBeltLike", "create.createItemOnBelt" -> {
                ItemStack stack = (ItemStack) a[2];
                if (stack == null || stack.isEmpty()) {
                    return false;
                }
                boolean belt = call.method.equals("create.createItemOnBelt");
                Step step = withPos(belt ? InstructionRegistry.CREATE_CREATE_ITEM_ON_BELT
                        : InstructionRegistry.CREATE_CREATE_ITEM_ON_BELT_LIKE, a[0]);
                step.params.addProperty("direction", direction(a[1]));
                step.params.addProperty("item", item(stack));
                if (belt) {
                    return produces(step, call);
                }
                emit(step);
            }
            case "create.removeItemsFromBelt" -> emit(withPos(InstructionRegistry.CREATE_REMOVE_ITEMS_FROM_BELT, a[0]));
            case "create.stallBeltItem" -> {
                return consumes(InstructionRegistry.CREATE_STALL_BELT_ITEM, a[0],
                        step -> step.params.addProperty("stalled", (Boolean) a[1]));
            }
            case "create.changeBeltItemTo" -> {
                ItemStack stack = (ItemStack) a[1];
                if (stack == null || stack.isEmpty()) {
                    return false;
                }
                return consumes(InstructionRegistry.CREATE_CHANGE_BELT_ITEM, a[0],
                        step -> step.params.addProperty("item", item(stack)));
            }
            case "create.setKineticSpeed" -> {
                Step step = withSelection(InstructionRegistry.WORLD_SET_KINETIC_SPEED, a[0]);
                step.params.addProperty("rpm", round(num(a[1])));
                emit(step);
            }
            case "create.multiplyKineticSpeed" -> {
                Step step = withSelection(InstructionRegistry.WORLD_MULTIPLY_KINETIC_SPEED, a[0]);
                step.params.addProperty("factor", round(num(a[1])));
                emit(step);
            }
            case "create.modifyKineticSpeed" -> {
                return modifyKineticSpeed(a[0], (UnaryOperator<Float>) a[1]);
            }
            case "create.propagatePipeChange" -> emit(withPos(InstructionRegistry.CREATE_PROPAGATE_PIPE_CHANGE, a[0]));
            case "create.setFilterData" -> {
                List<BlockPos> positions = positions(a[0]);
                ItemStack stack = (ItemStack) a[2];
                if (positions.size() != 1 || stack == null || stack.isEmpty()) {
                    return false;
                }
                Step step = withPos(InstructionRegistry.CREATE_SET_FILTER_DATA, positions.get(0));
                step.params.addProperty("item", item(stack));
                step.params.addProperty("beType", ((Class<?>) a[1]).getName());
                emit(step);
            }
            case "create.instructArm" -> {
                Step step = withPos(InstructionRegistry.CREATE_INSTRUCT_ARM, a[0]);
                step.params.addProperty("phase", ((Enum<?>) a[1]).name());
                ItemStack stack = (ItemStack) a[2];
                step.params.addProperty("item", stack == null || stack.isEmpty() ? "" : item(stack));
                step.params.addProperty("targetPoint", (Integer) a[3]);
                emit(step);
            }
            case "create.flapFunnel" -> {
                Step step = withPos(InstructionRegistry.CREATE_FLAP_FUNNEL, a[0]);
                step.params.addProperty("outward", (Boolean) a[1]);
                emit(step);
            }
            case "create.setCraftingResult" -> {
                ItemStack stack = (ItemStack) a[1];
                if (stack == null || stack.isEmpty()) {
                    return false;
                }
                Step step = withPos(InstructionRegistry.CREATE_SET_CRAFTING_RESULT, a[0]);
                step.params.addProperty("item", item(stack));
                emit(step);
            }
            case "create.connectCrafterInvs" -> {
                Step step = withPos(InstructionRegistry.CREATE_CONNECT_CRAFTER_INVS, a[0]);
                step.params.add("pos2", pos((BlockPos) a[1]));
                emit(step);
            }
            case "create.toggleControls" -> emit(withPos(InstructionRegistry.CREATE_TOGGLE_CONTROLS, a[0]));
            case "create.animateTrainStation" -> {
                Step step = withPos(InstructionRegistry.CREATE_ANIMATE_TRAIN_STATION, a[0]);
                step.params.addProperty("trainPresent", (Boolean) a[1]);
                emit(step);
            }
            case "create.conductorBlaze" -> {
                Step step = withPos(InstructionRegistry.CREATE_CONDUCTOR_BLAZE, a[0]);
                step.params.addProperty("conductor", (Boolean) a[1]);
                emit(step);
            }
            case "create.changeSignalState" -> {
                Step step = withPos(InstructionRegistry.CREATE_CHANGE_SIGNAL_STATE, a[0]);
                step.params.addProperty("state", ((Enum<?>) a[1]).name());
                emit(step);
            }
            case "create.setDisplayBoardText" -> {
                Step step = withPos(InstructionRegistry.CREATE_SET_DISPLAY_BOARD_TEXT, a[0]);
                step.params.addProperty("line", (Integer) a[1]);
                Component text = (Component) a[2];
                if (text != null && text.getContents() instanceof TranslatableContents translatable
                        && translatable.getArgs().length == 0 && text.getSiblings().isEmpty()) {
                    step.params.addProperty("text", translatable.getKey());
                    step.params.addProperty("translatable", true);
                } else {
                    step.params.addProperty("text", text == null ? "" : text.getString());
                    step.params.addProperty("translatable", false);
                }
                emit(step);
            }
            case "create.dyeDisplayBoard" -> {
                Step step = withPos(InstructionRegistry.CREATE_DYE_DISPLAY_BOARD, a[0]);
                step.params.addProperty("line", (Integer) a[1]);
                step.params.addProperty("color", ((Enum<?>) a[2]).name());
                emit(step);
            }
            case "create.flashDisplayLink" -> emit(withPos(InstructionRegistry.CREATE_FLASH_DISPLAY_LINK, a[0]));
            case "create.superGlue" -> {
                Step step = withPos(InstructionRegistry.CREATE_SUPER_GLUE, a[0]);
                step.params.addProperty("direction", direction(a[1]));
                step.params.addProperty("fullBlock", (Boolean) a[2]);
                emit(step);
            }
            case "create.rotationSpeedIndicator" ->
                emit(withPos(InstructionRegistry.CREATE_ROTATION_SPEED_INDICATOR, a[0]));
            case "create.rotationDirectionIndicator" ->
                emit(withPos(InstructionRegistry.CREATE_ROTATION_DIRECTION_INDICATOR, a[0]));
            case "create.birbOnTurntable", "create.birbOnSpinnyShaft" -> {
                Step step = withPos(call.method.equals("create.birbOnTurntable")
                        ? InstructionRegistry.CREATE_BIRB_ON_TURNTABLE
                        : InstructionRegistry.CREATE_BIRB_ON_SPINNY_SHAFT, a[0]);
                return produces(step, call);
            }
            case "create.conductorBirb" -> {
                return consumes(InstructionRegistry.CREATE_CONDUCTOR_BIRB, a[0],
                        step -> step.params.addProperty("conductor", (Boolean) a[1]));
            }
            case "overlay.showText" -> {
                return text(call, false, indices);
            }
            case "overlay.showOutlineWithText" -> {
                return text(call, true, indices);
            }
            case "overlay.showControls" -> {
                return controls(call);
            }
            case "overlay.chaseBoundingBoxOutline" -> {
                AABB box = (AABB) a[2];
                Step step = new Step(InstructionRegistry.OVERLAY_CHASE_BOX);
                step.params.add("from", vec(new Vec3(box.minX, box.minY, box.minZ)));
                step.params.add("to", vec(new Vec3(box.maxX, box.maxY, box.maxZ)));
                step.params.addProperty("color", palette(a[0]));
                step.params.addProperty("slot", slot(a[1]));
                step.ticks = (Integer) a[3];
                emit(step);
            }
            case "overlay.showCenteredScrollInput", "overlay.showScrollInput" -> {
                boolean centered = call.method.equals("overlay.showCenteredScrollInput");
                Step step = new Step(InstructionRegistry.OVERLAY_SCROLL_INPUT);
                step.params.add("pos", vec(centered ? Vec3.atCenterOf((BlockPos) a[0]) : (Vec3) a[0]));
                step.params.addProperty("direction", direction(a[1]));
                step.params.addProperty("centered", centered);
                step.ticks = (Integer) a[2];
                emit(step);
            }
            case "overlay.showRepeaterScrollInput" -> {
                Step step = withPos(InstructionRegistry.OVERLAY_REPEATER_INPUT, a[0]);
                step.ticks = (Integer) a[1];
                emit(step);
            }
            case "overlay.showFilterSlotInput" -> {
                Step step = new Step(InstructionRegistry.OVERLAY_FILTER_SLOT);
                step.params.add("pos", vec((Vec3) a[0]));
                step.params.addProperty("side", a[1] == null ? "NONE" : direction(a[1]));
                step.ticks = (Integer) a[2];
                emit(step);
            }
            case "overlay.showLine" -> {
                Step step = new Step(InstructionRegistry.OVERLAY_LINE);
                step.params.addProperty("color", palette(a[0]));
                step.params.add("from", vec((Vec3) a[1]));
                step.params.add("to", vec((Vec3) a[2]));
                step.ticks = (Integer) a[3];
                step.params.addProperty("big", (Boolean) a[4]);
                emit(step);
            }
            case "overlay.showOutline" -> {
                Step step = withSelection(InstructionRegistry.OVERLAY_OUTLINE, a[2]);
                step.params.addProperty("color", palette(a[0]));
                step.params.addProperty("text", "");
                step.params.addProperty("keyframe", false);
                step.ticks = (Integer) a[3];
                emit(step);
            }
            case "effects.emitParticles" -> {
                ImportRecorder.Emitter emitter = rec.emitters.get(a[1]);
                String particle = emitter == null ? null : particle(emitter.data());
                if (particle == null) {
                    return false;
                }
                Step step = new Step(InstructionRegistry.EFFECT_PARTICLES);
                step.params.addProperty("particle", particle);
                step.params.add("pos", vec((Vec3) a[0]));
                step.params.add("motion", vec(emitter.motion()));
                step.params.addProperty("count", round(num(a[2])));
                step.params.addProperty("cycles", (Integer) a[3]);
                step.params.addProperty("emitter", emitter.withinBlockSpace() ? "WITHIN_BLOCK_SPACE" : "SIMPLE");
                emit(step);
            }
            case "effects.indicateRedstone" -> emit(withPos(InstructionRegistry.EFFECT_INDICATE_REDSTONE, a[0]));
            case "effects.indicateSuccess" -> emit(withPos(InstructionRegistry.EFFECT_INDICATE_SUCCESS, a[0]));
            case "effects.createRedstoneParticles" -> {
                Step step = withPos(InstructionRegistry.EFFECT_REDSTONE_PARTICLES, a[0]);
                step.params.addProperty("color", String.format(Locale.ROOT, "0x%06X", ((Integer) a[1]) & 0xFFFFFF));
                step.params.addProperty("amount", (Integer) a[2]);
                emit(step);
            }
            case "special.createBirb" -> {
                Step step = new Step(InstructionRegistry.SPECIAL_CREATE_BIRB);
                step.params.add("pos", vec((Vec3) a[0]));
                if (!pose(step, a[1])) {
                    return false;
                }
                return produces(step, call);
            }
            case "special.changeBirbPose" -> {
                Step probe = new Step(InstructionRegistry.SPECIAL_CHANGE_BIRB_POSE);
                if (!pose(probe, a[1])) {
                    return false;
                }
                return consumes(InstructionRegistry.SPECIAL_CHANGE_BIRB_POSE, a[0], step -> {
                    step.params.add("pose", probe.params.get("pose"));
                    if (probe.params.has("componentPos")) {
                        step.params.add("componentPos", probe.params.get("componentPos"));
                    }
                });
            }
            case "special.movePointOfInterest" -> {
                Step step = new Step(InstructionRegistry.SPECIAL_MOVE_POI);
                step.params.add("pos", vec((Vec3) a[0]));
                emit(step);
            }
            case "special.rotateParrot" -> {
                return consumes(InstructionRegistry.SPECIAL_ROTATE_PARROT, a[0], step -> {
                    step.params.addProperty("rx", round(num(a[1])));
                    step.params.addProperty("ry", round(num(a[2])));
                    step.params.addProperty("rz", round(num(a[3])));
                    animated(step, a[4]);
                });
            }
            case "special.moveParrot", "special.moveCart" -> {
                String type = call.method.equals("special.moveParrot")
                        ? InstructionRegistry.SPECIAL_MOVE_PARROT : InstructionRegistry.SPECIAL_MOVE_CART;
                return consumes(type, a[0], step -> {
                    step.params.add("offset", vec((Vec3) a[1]));
                    animated(step, a[2]);
                });
            }
            case "special.createCart" -> {
                String cart = cartType(a[2]);
                if (cart == null) {
                    return false;
                }
                Step step = new Step(InstructionRegistry.SPECIAL_CREATE_CART);
                step.params.add("pos", vec((Vec3) a[0]));
                step.params.addProperty("angle", round(num(a[1])));
                step.params.addProperty("cartType", cart);
                return produces(step, call);
            }
            case "special.rotateCart" -> {
                return consumes(InstructionRegistry.SPECIAL_ROTATE_CART, a[0], step -> {
                    step.params.addProperty("yRotation", round(num(a[1])));
                    animated(step, a[2]);
                });
            }
            case "special.hideElement" -> {
                return consumes(InstructionRegistry.SPECIAL_HIDE_ELEMENT, a[0],
                        step -> step.params.addProperty("direction", direction(a[1])));
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static void animated(Step step, Object duration) {
        int ticks = (Integer) duration;
        if (ticks <= 0) {
            step.params.addProperty("instant", true);
        } else {
            step.ticks = ticks;
        }
    }

    private boolean produces(Step step, ImportRecorder.Call call) {
        String name = rec.linkNames.get(call.result);
        if (name == null) {
            return false;
        }
        step.params.addProperty("link", name);
        emit(step);
        return true;
    }

    private boolean consumes(String type, Object link, Consumer<Step> fill) {
        String target = link(link);
        if (target == null) {
            return false;
        }
        Step step = new Step(type);
        step.params.addProperty("target", target);
        fill.accept(step);
        emit(step);
        return true;
    }

    private boolean text(ImportRecorder.Call call, boolean outline, List<Integer> indices) {
        Object element = elementOf(call, "TextInstruction");
        if (element == null) {
            return false;
        }
        int duration = (Integer) call.args[outline ? 1 : 0];
        return textStep(element, duration, outline ? call.args[0] : null,
                indices.isEmpty() ? -1 : indices.get(indices.size() - 1) + 1);
    }

    private boolean decodeText(int index, net.createmod.ponder.foundation.instruction.TextInstruction instruction) {
        if (Reflect.get(instruction, "outline") != null) {
            return false;
        }
        Object element = Reflect.get(instruction, "element");
        int total = Reflect.totalTicks(instruction);
        if (element == null || total < 0) {
            return false;
        }
        return textStep(element, Math.max(1, total - 10), null, index + 1);
    }

    private boolean textStep(Object element, int duration, Object outlineSelection, int end) {
        boolean outline = outlineSelection != null;
        String text;
        try {
            Object getter = Reflect.get(element, "textGetter");
            text = getter instanceof Supplier<?> supplier ? String.valueOf(supplier.get()) : "";
        } catch (RuntimeException e) {
            text = "";
        }
        Vec3 anchor = Reflect.get(element, "vec", Vec3.class);
        Boolean near = Reflect.get(element, "nearScene", Boolean.class);
        Integer y = Reflect.get(element, "y", Integer.class);
        Object palette = Reflect.get(element, "palette");

        Step step;
        if (outline) {
            step = withSelection(InstructionRegistry.OVERLAY_OUTLINE, outlineSelection);
            step.params.addProperty("text", text);
            step.params.addProperty("keyframe", false);
            step.params.addProperty("placeNearTarget", Boolean.TRUE.equals(near));
        } else {
            step = new Step(InstructionRegistry.OVERLAY_TEXT);
            step.params.addProperty("text", text);
            if (anchor != null) {
                step.params.add("pos", vec(anchor));
                step.params.addProperty("anchored", true);
                step.params.addProperty("placeNearTarget", Boolean.TRUE.equals(near));
            } else {
                step.params.addProperty("anchored", false);
                step.params.addProperty("placeNearTarget", false);
                step.params.addProperty("independentY", y == null ? 0 : y);
            }
        }
        step.params.addProperty("color", palette(palette));
        step.ticks = duration;
        emit(step);
        lastText = step;
        lastTextEnd = end;
        return true;
    }

    private boolean controls(ImportRecorder.Call call) {
        Object element = elementOf(call, "ShowInputInstruction");
        if (element == null) {
            return false;
        }
        Step step = new Step(InstructionRegistry.OVERLAY_CONTROLS);
        step.params.add("pos", vec((Vec3) call.args[0]));
        step.params.addProperty("pointing", ((Pointing) call.args[1]).name());
        step.ticks = (Integer) call.args[2];

        Object icon = Reflect.get(element, "icon");
        String click = "NONE";
        String iconName = "";
        if (icon == PonderGuiTextures.ICON_LMB) {
            click = "LEFT";
        } else if (icon == PonderGuiTextures.ICON_RMB) {
            click = "RIGHT";
        } else if (icon == PonderGuiTextures.ICON_SCROLL) {
            click = "SCROLL";
        } else if (icon != null) {
            iconName = allIconsName(icon);
            if (iconName == null) {
                return false;
            }
        }
        step.params.addProperty("click", click);
        step.params.addProperty("icon", iconName);

        ItemStack stack = Reflect.get(element, "item", ItemStack.class);
        step.params.addProperty("item", stack == null || stack.isEmpty() ? "" : item(stack));

        Object key = Reflect.get(element, "key");
        String modifier = "NONE";
        if (key instanceof ResourceLocation id) {
            modifier = switch (id.getPath()) {
                case "sneak_and" -> "SNEAK";
                case "ctrl_and" -> "CTRL";
                default -> null;
            };
            if (modifier == null) {
                return false;
            }
        }
        step.params.addProperty("modifier", modifier);
        emit(step);
        return true;
    }

    private Object elementOf(ImportRecorder.Call call, String instructionClass) {
        for (PonderInstruction instruction : call.instructions) {
            if (instruction.getClass().getSimpleName().equals(instructionClass)) {
                return Reflect.get(instruction, "element");
            }
        }
        return null;
    }

    private static String allIconsName(Object icon) {
        try {
            Class<?> owner = Class.forName("com.simibubi.create.foundation.gui.AllIcons");
            for (var field : owner.getFields()) {
                if (java.lang.reflect.Modifier.isStatic(field.getModifiers()) && field.get(null) == icon) {
                    return field.getName();
                }
            }
        } catch (ReflectiveOperationException | LinkageError ignored) {
        }
        return null;
    }

    private boolean modifyBlocks(List<BlockPos> positions, UnaryOperator<BlockState> func, boolean particles,
            Object selection, BlockPos single) {
        BlockState before = null;
        for (BlockPos pos : positions) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()) {
                before = state;
                break;
            }
        }
        if (before == null) {
            return false;
        }
        BlockState after = func.apply(before);
        if (after == null) {
            return false;
        }
        String setType = single != null ? InstructionRegistry.WORLD_MODIFY_BLOCK : InstructionRegistry.WORLD_MODIFY_BLOCKS;
        if (after.getBlock() != before.getBlock()) {
            if (single != null) {
                Step step = withPos(InstructionRegistry.WORLD_SET_BLOCK, single);
                step.params.addProperty("block", state(after));
                step.params.addProperty("particles", particles);
                emit(step);
                return true;
            }
            Step step = withSelection(setType, selection);
            step.params.addProperty("op", "KEEP_PROPERTIES_CHANGE_BLOCK");
            step.params.addProperty("block", state(after));
            step.params.addProperty("particles", particles);
            emit(step);
            return true;
        }
        List<Step> steps = new ArrayList<>();
        for (Property<?> property : after.getProperties()) {
            Comparable<?> was = before.getValue(property);
            Comparable<?> now = after.getValue(property);
            if (was.equals(now)) {
                continue;
            }
            Step step = single != null ? withPos(setType, single) : withSelection(setType, selection);
            step.params.addProperty("op", "SET_PROPERTY");
            step.params.addProperty("property", property.getName());
            step.params.addProperty("value", valueName(property, now));
            step.params.addProperty("particles", particles && steps.isEmpty());
            steps.add(step);
        }
        if (steps.isEmpty()) {
            return false;
        }
        steps.forEach(this::emit);
        return true;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static String valueName(Property property, Comparable value) {
        return property.getName(value);
    }

    private boolean modifyBlockEntityNbt(Object selection, Class<? extends BlockEntity> type,
            Consumer<CompoundTag> consumer, boolean redraw) {
        CompoundTag before = null;
        for (BlockPos pos : positions(selection)) {
            BlockEntity be = level.getBlockEntity(pos);
            if (type.isInstance(be)) {
                before = be.saveWithFullMetadata(level.registryAccess());
                break;
            }
        }
        if (before == null) {
            before = new CompoundTag();
        }
        CompoundTag after = before.copy();
        consumer.accept(after);
        CompoundTag changed = diff(before, after);
        if (changed == null) {
            return false;
        }
        CompoundTag fromEmpty = new CompoundTag();
        try {
            consumer.accept(fromEmpty);
        } catch (RuntimeException e) {
            return false;
        }
        if (!changed.equals(diff(new CompoundTag(), fromEmpty))) {
            return false;
        }
        Step step = withSelection(InstructionRegistry.WORLD_MODIFY_BE_NBT, selection);
        step.params.add("edits", new JsonArray());
        step.params.addProperty("snbt", changed.toString());
        step.params.addProperty("redraw", redraw);
        emit(step);
        return true;
    }

    private boolean modifyBlockEntity(BlockPos pos, Class<? extends BlockEntity> type, Consumer<BlockEntity> consumer) {
        BlockEntity be = level.getBlockEntity(pos);
        if (type.isInstance(be)) {
            try {
                consumer.accept(be);
            } catch (RuntimeException ignored) {
            }
        }
        return false;
    }

    private static CompoundTag diff(CompoundTag before, CompoundTag after) {
        CompoundTag changed = new CompoundTag();
        for (String key : after.getAllKeys()) {
            if (key.equals("x") || key.equals("y") || key.equals("z") || key.equals("id")) {
                continue;
            }
            Tag value = after.get(key);
            if (value != null && !value.equals(before.get(key))) {
                changed.put(key, value.copy());
            }
        }
        return changed.isEmpty() ? null : changed;
    }

    private boolean modifyKineticSpeed(Object selection, UnaryOperator<Float> func) {
        float one = func.apply(1f);
        float two = func.apply(2f);
        if (one == two) {
            Step step = withSelection(InstructionRegistry.WORLD_SET_KINETIC_SPEED, selection);
            step.params.addProperty("rpm", round(one));
            emit(step);
            return true;
        }
        if (Math.abs(two - 2 * one) < 1e-4f && Math.abs(func.apply(0f)) < 1e-6f) {
            Step step = withSelection(InstructionRegistry.WORLD_MULTIPLY_KINETIC_SPEED, selection);
            step.params.addProperty("factor", round(one));
            emit(step);
            return true;
        }
        return false;
    }

    private boolean createEntity(ImportRecorder.Call call, Function<Level, Entity> factory) {
        Entity entity = factory.apply(level);
        if (entity == null) {
            return false;
        }
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (type == null) {
            return false;
        }
        Step step = new Step(InstructionRegistry.WORLD_CREATE_ENTITY);
        step.params.addProperty("entityType", type.toString());
        step.params.add("pos", vec(entity.position()));
        step.params.addProperty("yaw", round(entity.getYRot()));
        CompoundTag nbt = entity.saveWithoutId(new CompoundTag());
        Entity fresh = entity.getType().create(level);
        CompoundTag baseline = fresh == null ? new CompoundTag() : fresh.saveWithoutId(new CompoundTag());
        CompoundTag changed = diff(baseline, nbt);
        if (changed != null) {
            changed.remove("UUID");
        }
        step.params.addProperty("nbt", changed == null || changed.isEmpty() ? "" : changed.toString());
        return produces(step, call);
    }

    private boolean pose(Step step, Object supplierArg) {
        if (!(supplierArg instanceof Supplier<?> supplier)) {
            return false;
        }
        Object pose = supplier.get();
        Class<?> type = pose == null ? null : pose.getClass();
        String name;
        if (type == CreateSceneBuilder.SpecialInstructions.ParrotSpinOnComponentPose.class) {
            BlockPos component = Reflect.get(pose, "componentPos", BlockPos.class);
            if (component == null) {
                return false;
            }
            step.params.add("componentPos", pos(component));
            name = "SPIN_ON_COMPONENT";
        } else if (type == ParrotPose.FacePointOfInterestPose.class) {
            name = "FACE_POINT_OF_INTEREST";
        } else if (type == ParrotPose.FaceCursorPose.class) {
            name = "FACE_CURSOR";
        } else if (type == ParrotPose.FlappyPose.class) {
            name = "FLAPPY";
        } else if (type == ParrotPose.DancePose.class) {
            name = "DANCE";
        } else {
            return false;
        }
        step.params.addProperty("pose", name);
        return true;
    }

    private String cartType(Object constructor) {
        if (!(constructor instanceof net.createmod.ponder.api.element.MinecartElement.MinecartConstructor make)) {
            return null;
        }
        AbstractMinecart cart;
        try {
            cart = make.create(level, 0, 0, 0);
        } catch (RuntimeException e) {
            return null;
        }
        if (cart == null) {
            return null;
        }
        Class<?> type = cart.getClass();
        if (type == MinecartChest.class) {
            return "CHEST";
        }
        if (type == Minecart.class) {
            return "MINECART";
        }
        if (type == MinecartFurnace.class) {
            return "FURNACE";
        }
        if (type == MinecartHopper.class) {
            return "HOPPER";
        }
        if (type == MinecartTNT.class) {
            return "TNT";
        }
        if (type == MinecartCommandBlock.class) {
            return "COMMAND_BLOCK";
        }
        if (type == MinecartSpawner.class) {
            return "SPAWNER";
        }
        return null;
    }

    private void simulate(PonderInstruction instruction) {
        try {
            if (instruction instanceof ReplaceBlocksInstruction replace) {
                simulateBlocks(replace);
            } else if (instruction instanceof BlockEntityDataInstruction data) {
                simulateData(data);
            }
        } catch (RuntimeException e) {
            EasyPonders.LOGGER.debug("EasyPonders: import could not follow {} in its world copy",
                    instruction.getClass().getSimpleName(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private void simulateBlocks(ReplaceBlocksInstruction replace) {
        Selection selection = Reflect.get(replace, "selection", Selection.class);
        Object func = Reflect.get(replace, "stateToUse");
        Boolean replaceAir = Reflect.get(replace, "replaceAir", Boolean.class);
        if (selection == null || !(func instanceof UnaryOperator<?>) || replaceAir == null) {
            return;
        }
        UnaryOperator<BlockState> op = (UnaryOperator<BlockState>) func;
        for (BlockPos pos : selection) {
            if (!level.getBounds().isInside(pos)) {
                continue;
            }
            BlockState previous = level.getBlockState(pos);
            if (!replaceAir && previous.isAir()) {
                continue;
            }
            level.setBlockAndUpdate(pos.immutable(), op.apply(previous));
        }
    }

    @SuppressWarnings("unchecked")
    private void simulateData(BlockEntityDataInstruction data) {
        Selection selection = Reflect.get(data, "selection", Selection.class);
        Object func = Reflect.get(data, "data");
        Object type = Reflect.get(data, "type");
        if (selection == null || !(func instanceof UnaryOperator<?>) || !(type instanceof Class<?> beType)) {
            return;
        }
        UnaryOperator<CompoundTag> op = (UnaryOperator<CompoundTag>) func;
        for (BlockPos pos : selection) {
            BlockEntity be = level.getBlockEntity(pos);
            if (beType.isInstance(be)) {
                be.loadWithComponents(op.apply(be.saveWithFullMetadata(level.registryAccess())),
                        level.registryAccess());
            }
        }
    }

    private Step withPos(String type, Object pos) {
        Step step = new Step(type);
        step.params.add("pos", pos((BlockPos) pos));
        return step;
    }

    private Step withSelection(String type, Object selection) {
        Step step = new Step(type);
        step.params.addProperty("selection", selection(selection));
        return step;
    }

    private String link(Object link) {
        return link == null ? null : rec.linkNames.get(link);
    }

    private String slot(Object slot) {
        if (slot instanceof String text && !text.isBlank()) {
            return text;
        }
        return slotNames.computeIfAbsent(slot, s -> "slot" + (++slotCounter));
    }

    private static String direction(Object direction) {
        return direction instanceof Direction d ? d.name() : "UP";
    }

    private static String palette(Object palette) {
        return palette instanceof PonderPalette p ? p.name() : "WHITE";
    }

    private String item(ItemStack stack) {
        if (!stack.getComponentsPatch().isEmpty()) {
            try {
                return stack.save(level.registryAccess()).toString();
            } catch (RuntimeException ignored) {
            }
        }
        return net.multyfora.easyponders.ponder.ItemStacks.format(
                BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount());
    }

    private static String state(BlockState state) {
        return BlockStateParser.serialize(state);
    }

    private String particle(ParticleOptions options) {
        try {
            var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            Tag encoded = ParticleTypes.CODEC.encodeStart(ops, options).getOrThrow();
            if (!(encoded instanceof CompoundTag tag)) {
                return null;
            }
            String type = tag.getString("type");
            tag.remove("type");
            return tag.isEmpty() ? type : type + tag;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static double num(Object value) {
        return value instanceof Number n ? n.doubleValue() : 0;
    }

    private static double round(double value) {
        float asFloat = (float) value;
        if ((double) asFloat == value && Float.isFinite(asFloat)) {
            return Double.parseDouble(Float.toString(asFloat));
        }
        return value;
    }

    private static JsonArray vec(Vec3 vec) {
        JsonArray array = new JsonArray();
        array.add(round(vec.x));
        array.add(round(vec.y));
        array.add(round(vec.z));
        return array;
    }

    private static JsonArray pos(BlockPos pos) {
        JsonArray array = new JsonArray();
        array.add(pos.getX());
        array.add(pos.getY());
        array.add(pos.getZ());
        return array;
    }

    private List<BlockPos> positions(Object selection) {
        List<BlockPos> positions = new ArrayList<>();
        if (selection instanceof SelectionRecipe recipe) {
            positions.addAll(SelectionBlocks.of(recipe, scene.getBounds()));
        }
        positions.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY)
                .thenComparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getX));
        return positions;
    }

    private String selection(Object arg) {
        SelectionRecipe recipe = arg instanceof SelectionRecipe r ? r : SelectionRecipe.prim("everywhere");
        return define(recipe);
    }

    private String define(SelectionRecipe recipe) {
        String existing = selectionNames.get(recipe);
        if (existing != null) {
            return existing;
        }
        SelectionDef def;
        switch (recipe) {
            case SelectionRecipe.Prim prim -> def = primitive(prim);
            case SelectionRecipe.Compound compound -> {
                String base = define(compound.base());
                JsonArray ops = new JsonArray();
                for (SelectionRecipe.Op op : compound.ops()) {
                    JsonObject entry = new JsonObject();
                    entry.addProperty("op", op.add() ? "ADD" : "SUBTRACT");
                    entry.addProperty("selection", define(op.other()));
                    ops.add(entry);
                }
                def = new SelectionDef(unique("group" + (++groupCounter)), "compose");
                def.params.addProperty("base", base);
                def.params.add("ops", ops);
            }
            case SelectionRecipe.Blocks blocks -> {
                List<SelectionRecipe> boxes = SelectionBlocks.boxes(blocks.positions());
                if (boxes.size() == 1) {
                    String name = define(boxes.get(0));
                    selectionNames.put(recipe, name);
                    return name;
                }
                List<SelectionRecipe.Op> ops = new ArrayList<>();
                SelectionRecipe base = boxes.isEmpty() ? SelectionRecipe.prim("everywhere") : boxes.get(0);
                if (boxes.isEmpty()) {
                    ops.add(new SelectionRecipe.Op(false, base));
                }
                for (int i = 1; i < boxes.size(); i++) {
                    ops.add(new SelectionRecipe.Op(true, boxes.get(i)));
                }
                String name = define(new SelectionRecipe.Compound(base, List.copyOf(ops)));
                selectionNames.put(recipe, name);
                return name;
            }
        }
        out.selections.add(def);
        selectionNames.put(recipe, def.name);
        return def.name;
    }

    private SelectionDef primitive(SelectionRecipe.Prim prim) {
        int[] v = prim.values();
        SelectionDef def;
        switch (prim.kind()) {
            case "position" -> {
                def = new SelectionDef(unique("pos_" + joined(v)), "position");
                def.params.add("pos", ints(v[0], v[1], v[2]));
            }
            case "fromTo" -> {
                def = new SelectionDef(unique("box_" + joined(v[0], v[1], v[2]) + "_to_" + joined(v[3], v[4], v[5])),
                        "fromTo");
                def.params.add("from", ints(v[0], v[1], v[2]));
                def.params.add("to", ints(v[3], v[4], v[5]));
            }
            case "column" -> {
                def = new SelectionDef(unique("column_" + joined(v)), "column");
                def.params.addProperty("x", v[0]);
                def.params.addProperty("z", v[1]);
            }
            case "layer" -> {
                def = new SelectionDef(unique("layer_" + joined(v)), "layer");
                def.params.addProperty("layer", v[0]);
            }
            case "layersFrom" -> {
                def = new SelectionDef(unique("layers_from_" + joined(v)), "layersFrom");
                def.params.addProperty("from", v[0]);
            }
            case "layers" -> {
                int to = v[0] + Math.max(1, v[1]) - 1;
                def = new SelectionDef(unique("layers_" + joined(v[0]) + "_to_" + joined(to)), "layers");
                def.params.addProperty("from", v[0]);
                def.params.addProperty("to", to);
            }
            default -> def = new SelectionDef(unique("everywhere"), "everywhere");
        }
        return def;
    }

    private String unique(String base) {
        String candidate = base;
        int counter = 2;
        while (takenNames.contains(candidate)) {
            candidate = base + "_" + counter++;
        }
        takenNames.add(candidate);
        return candidate;
    }

    private static String joined(int... values) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                out.append('_');
            }
            out.append(values[i] < 0 ? "m" + (-values[i]) : String.valueOf(values[i]));
        }
        return out.toString();
    }

    private static JsonArray ints(int... values) {
        JsonArray array = new JsonArray();
        for (int value : values) {
            array.add(value);
        }
        return array;
    }
}
