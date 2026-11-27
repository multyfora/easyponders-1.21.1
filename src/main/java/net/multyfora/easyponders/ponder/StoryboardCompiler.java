package net.multyfora.easyponders.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.ParticleEmitter;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.createmod.ponder.foundation.instruction.RotateSceneInstruction;
import net.createmod.ponder.foundation.registration.PonderSceneRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.multyfora.easyponders.Config;
import net.multyfora.easyponders.EasyPonders;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public final class StoryboardCompiler {
    private StoryboardCompiler() {
    }

    public static void play(ProjectModel.SceneDef sceneDef0, SceneBuilder scene, SceneBuildingUtil util) {
        ProjectModel.SceneDef sceneDef = SceneNormalizer.normalize(sceneDef0);
        CreateSceneBuilder create = new CreateSceneBuilder(scene);
        int[] base = sceneDef.basePlate != null && sceneDef.basePlate.length == 3
                ? sceneDef.basePlate
                : new int[]{0, 0, 5};
        scene.configureBasePlate(base[0], base[1], base[2]);
        scene.title(PonderLangKeys.locationId(sceneDef),
                sceneDef.titleFallback.isBlank() ? sceneDef.id : sceneDef.titleFallback);
        if (sceneDef.scale != null && sceneDef.scale != 1f) {
            scene.scaleSceneView(sceneDef.scale);
        }
        if (sceneDef.offsetY != null && sceneDef.offsetY != 0f) {
            scene.setSceneOffsetY(sceneDef.offsetY);
        }
        if (sceneDef.removeShadow) {
            scene.removeShadow();
        }

        if (needsBasePlate(sceneDef)) {
            scene.showBasePlate();
        }

        Path staged = stageSchematic(sceneDef, scene);
        SceneBuildingUtil geometry = staged != null ? scene.getScene().getSceneBuildingUtil() : util;
        if (staged != null && !hasRevealStep(sceneDef)) {
            revealStaged(sceneDef, scene, geometry, staged);
        }

        boolean baseShown = staged != null && !hasRevealStep(sceneDef);
        boolean finished = false;
        java.util.Map<String, net.createmod.ponder.api.element.ElementLink<?>> links = new java.util.HashMap<>();
        for (Step step : sceneDef.steps) {
            if (!step.enabled) {
                continue;
            }
            try {
                if (InstructionRegistry.WORLD_HIDE_SECTION.equals(step.type) && !baseShown) {
                    EasyPonders.LOGGER.warn("EasyPonders: hideSection in scene '{}' runs before anything "
                            + "has been shown; skipping it (Ponder cannot hide from an empty base section)",
                            sceneDef.id);
                } else {
                    finished |= playStep(sceneDef, step, create, scene, geometry, links);
                }
                int wait = TimelineClock.effectiveWait(step);
                if (wait > 0) {
                    scene.idle(wait);
                }
                if (InstructionRegistry.WORLD_SHOW_SECTION.equals(step.type)
                        || InstructionRegistry.SCENE_SHOW_BASE_PLATE.equals(step.type)) {
                    baseShown = true;
                }
            } catch (RuntimeException e) {
                EasyPonders.LOGGER.warn("EasyPonders: skipping failed step {} in scene '{}'",
                        step.type, sceneDef.id, e);
            }
        }
        if (!finished && sceneDef.autoFinish) {
            scene.markAsFinished();
        }
    }

    private static Path stageSchematic(ProjectModel.SceneDef sceneDef, SceneBuilder scene) {
        if (sceneDef.schematic == null || sceneDef.schematic.isBlank()) {
            return null;
        }
        Path file = SchematicStore.resolve(sceneDef.schematic);
        if (file == null) {
            EasyPonders.LOGGER.warn("EasyPonders: schematic '{}' not found; scene '{}' plays baseplate-only",
                    sceneDef.schematic, sceneDef.id);
            return null;
        }
        try (InputStream in = Files.newInputStream(file)) {
            StructureTemplate template = PonderSceneRegistry.loadSchematic(in);
            var level = scene.getScene().getWorld();
            boolean placed = template.placeInWorld(level, BlockPos.ZERO, BlockPos.ZERO,
                    new StructurePlaceSettings(), RandomSource.create(), 2);
            BeltChains.link(level, new java.util.ArrayList<>(level.getBlockMap().keySet()));
            level.createBackup();
            if (Config.verboseCompiler()) {
                EasyPonders.LOGGER.info("EasyPonders: staged '{}' ({} bytes, template {}, placeInWorld={}, "
                                + "{} blocks in level) for scene '{}'",
                        sceneDef.schematic, Files.size(file), template.getSize(), placed,
                        level.getBlockMap().size(), sceneDef.id);
            }
            return file;
        } catch (IOException | RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: failed to stage schematic '{}' for scene '{}'",
                    sceneDef.schematic, sceneDef.id, e);
            return null;
        }
    }

    public static boolean hideHasNothingToHide(ProjectModel.SceneDef sceneDef, Step hideStep) {
        if (hasStagedSchematic(sceneDef) && !hasRevealStep(sceneDef)) {
            return false;
        }
        if (sceneDef.steps == null) {
            return true;
        }
        for (Step step : sceneDef.steps) {
            if (step == hideStep) {
                return true;
            }
            if (step == null || !step.enabled || step.type == null) {
                continue;
            }
            if (InstructionRegistry.WORLD_SHOW_SECTION.equals(step.type)
                    || InstructionRegistry.SCENE_SHOW_BASE_PLATE.equals(step.type)) {
                return false;
            }
        }
        return true;
    }

    public static boolean hasRevealStep(ProjectModel.SceneDef sceneDef) {
        if (sceneDef.steps == null) {
            return false;
        }
        for (Step step : sceneDef.steps) {
            if (step == null || !step.enabled || step.type == null) {
                continue;
            }
            switch (step.type) {
                case InstructionRegistry.WORLD_SHOW_SECTION,
                     InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION,
                     InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION_IMMEDIATELY,
                     InstructionRegistry.WORLD_MAKE_SECTION_INDEPENDENT -> {
                    return true;
                }
                default -> {
                }
            }
        }
        return false;
    }

    private static void revealStaged(ProjectModel.SceneDef sceneDef, SceneBuilder scene,
            SceneBuildingUtil util, Path file) {
        int[] size = SchematicStore.readSize(file);
        Selection selection;
        if (size != null) {
            selection = util.select().fromTo(0, 0, 0, size[0] - 1, size[1] - 1, size[2] - 1);
        } else {
            selection = util.select().everywhere();
        }
        try {
            scene.world().showSection(selection, Direction.UP);
        } catch (RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: auto-reveal failed for scene '{}'", sceneDef.id, e);
        }
    }

    public static boolean needsBasePlate(ProjectModel.SceneDef sceneDef) {
        if (hasStagedSchematic(sceneDef)) {
            return false;
        }
        if (sceneDef.steps == null) {
            return true;
        }
        for (Step step : sceneDef.steps) {
            if (step == null || !step.enabled || step.type == null) {
                continue;
            }
            switch (step.type) {
                case InstructionRegistry.SCENE_SHOW_BASE_PLATE,
                     InstructionRegistry.WORLD_SHOW_SECTION,
                     InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION,
                     InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION_IMMEDIATELY,
                     InstructionRegistry.WORLD_MAKE_SECTION_INDEPENDENT,
                     InstructionRegistry.WORLD_SET_BLOCK,
                     InstructionRegistry.WORLD_SET_BLOCKS,
                     InstructionRegistry.WORLD_REPLACE_BLOCKS -> {
                    return false;
                }
                default -> {
                }
            }
        }
        return true;
    }

    public static boolean hasStagedSchematic(ProjectModel.SceneDef sceneDef) {
        if (sceneDef.schematic == null || sceneDef.schematic.isBlank()) {
            return false;
        }
        try {
            return SchematicStore.resolve(sceneDef.schematic) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean playStep(ProjectModel.SceneDef sceneDef, Step step, CreateSceneBuilder create,
            SceneBuilder scene, SceneBuildingUtil util,
            java.util.Map<String, net.createmod.ponder.api.element.ElementLink<?>> links) {
        if (step.type == null) {
            return false;
        }
        return switch (step.type) {
            case InstructionRegistry.SCENE_SHOW_BASE_PLATE -> {
                scene.showBasePlate();
                yield false;
            }
            case InstructionRegistry.SCENE_CONFIGURE_BASE_PLATE -> {
                scene.configureBasePlate(step.intParam("x", 0), step.intParam("z", 0),
                        step.intParam("size", 5));
                yield false;
            }
            case InstructionRegistry.SCENE_IDLE -> {
                int ticks = step.ticks > 0 ? step.ticks : step.intParam("ticks", 20);
                scene.idle(Math.max(1, ticks));
                yield false;
            }
            case InstructionRegistry.SCENE_IDLE_SECONDS -> {
                scene.idleSeconds(Math.max(1, step.intParam("seconds", 1)));
                yield false;
            }
            case InstructionRegistry.SCENE_KEYFRAME -> {
                scene.addKeyframe();
                yield false;
            }
            case InstructionRegistry.SCENE_LAZY_KEYFRAME -> {
                scene.addLazyKeyframe();
                yield false;
            }
            case InstructionRegistry.SCENE_ROTATE_CAMERA_Y -> {
                try {
                    scene.rotateCameraY(Float.parseFloat(step.stringParam("degrees", "90")));
                } catch (NumberFormatException e) {
                    scene.rotateCameraY(90f);
                }
                yield false;
            }
            case InstructionRegistry.SCENE_MARK_FINISHED -> {
                scene.markAsFinished();
                yield true;
            }
            case InstructionRegistry.SCENE_ROTATE_CAMERA -> {
                scene.addInstruction(new RotateSceneInstruction(
                        (float) step.doubleParam("x", 0.0), (float) step.doubleParam("y", 0.0),
                        step.boolParam("relative", true)));
                yield false;
            }
            case InstructionRegistry.SCENE_NEXT_UP -> {
                scene.setNextUpEnabled(step.boolParam("enabled", true));
                yield false;
            }
            case InstructionRegistry.WORLD_SHOW_SECTION ->
                playShow(sceneDef, step, scene, util, false, links);
            case InstructionRegistry.WORLD_CONFIGURE_STABILIZATION -> {
                net.createmod.ponder.api.element.ElementLink<net.createmod.ponder.api.element.WorldSectionElement>
                        link = sectionLink(sceneDef, step, links);
                if (link != null) {
                    double[] anchor = step.doubleArrayParam("anchor", new double[]{2.5, 1.5, 2.5});
                    scene.world().configureStabilization(link, new Vec3(anchor[0], anchor[1], anchor[2]));
                }
                yield false;
            }
            case InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION_IMMEDIATELY -> {
                storeLink(step, scene.world().showIndependentSectionImmediately(
                        resolveSelection(sceneDef, step, util)), links);
                yield false;
            }
            case InstructionRegistry.WORLD_MAKE_SECTION_INDEPENDENT -> {
                storeLink(step, scene.world().makeSectionIndependent(
                        resolveSelection(sceneDef, step, util)), links);
                yield false;
            }
            case InstructionRegistry.WORLD_SHOW_SECTION_AND_MERGE -> {
                net.createmod.ponder.api.element.ElementLink<net.createmod.ponder.api.element.WorldSectionElement>
                        link = sectionLink(sceneDef, step, links);
                if (link != null) {
                    scene.world().showSectionAndMerge(resolveSelection(sceneDef, step, util),
                            directionOf(step), link);
                }
                yield false;
            }
            case InstructionRegistry.WORLD_GLUE_BLOCK_ONTO -> {
                net.createmod.ponder.api.element.ElementLink<net.createmod.ponder.api.element.WorldSectionElement>
                        link = sectionLink(sceneDef, step, links);
                if (link != null) {
                    int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                    scene.world().glueBlockOnto(new BlockPos(pos[0], pos[1], pos[2]),
                            directionOf(step), link);
                }
                yield false;
            }
            case InstructionRegistry.WORLD_RESTORE_BLOCKS -> {
                scene.world().restoreBlocks(resolveSelection(sceneDef, step, util));
                yield false;
            }
            case InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION ->
                playShow(sceneDef, step, scene, util, true, links);
            case InstructionRegistry.WORLD_HIDE_SECTION -> {
                scene.world().hideSection(resolveSelection(sceneDef, step, util), directionOf(step));
                yield false;
            }
            case InstructionRegistry.WORLD_HIDE_INDEPENDENT_SECTION -> {
                net.createmod.ponder.api.element.ElementLink<net.createmod.ponder.api.element.WorldSectionElement>
                        link = sectionLink(sceneDef, step, links);
                if (link != null) {
                    scene.world().hideIndependentSection(link, directionOf(step));
                }
                yield false;
            }
            case InstructionRegistry.WORLD_MOVE_SECTION -> {
                net.createmod.ponder.api.element.ElementLink<net.createmod.ponder.api.element.WorldSectionElement>
                        link = sectionLink(sceneDef, step, links);
                if (link != null) {
                    double[] offset = step.doubleArrayParam("offset", new double[]{0, 1, 0});
                    int ticks = TimelineClock.animationTicks(step);
                    scene.world().moveSection(link, new Vec3(offset[0], offset[1], offset[2]), ticks);
                }
                yield false;
            }
            case InstructionRegistry.WORLD_ROTATE_SECTION -> {
                net.createmod.ponder.api.element.ElementLink<net.createmod.ponder.api.element.WorldSectionElement>
                        link = sectionLink(sceneDef, step, links);
                if (link != null) {
                    int ticks = TimelineClock.animationTicks(step);
                    scene.world().rotateSection(link, step.doubleParam("rx", 0.0),
                            step.doubleParam("ry", 90.0), step.doubleParam("rz", 0.0), ticks);
                }
                yield false;
            }
            case InstructionRegistry.WORLD_CONFIGURE_CENTER_OF_ROTATION -> {
                net.createmod.ponder.api.element.ElementLink<net.createmod.ponder.api.element.WorldSectionElement>
                        link = sectionLink(sceneDef, step, links);
                if (link != null) {
                    double[] anchor = step.doubleArrayParam("anchor", new double[]{2.5, 1.5, 2.5});
                    scene.world().configureCenterOfRotation(link, new Vec3(anchor[0], anchor[1], anchor[2]));
                }
                yield false;
            }
            case InstructionRegistry.WORLD_SET_BLOCK -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                scene.world().setBlock(new BlockPos(pos[0], pos[1], pos[2]),
                        blockOf(step), step.boolParam("particles", true));
                yield false;
            }
            case InstructionRegistry.WORLD_REPLACE_BLOCKS -> {
                scene.world().replaceBlocks(resolveSelection(sceneDef, step, util),
                        blockOf(step), step.boolParam("particles", true));
                yield false;
            }
            case InstructionRegistry.WORLD_SET_BLOCKS -> {
                scene.world().setBlocks(resolveSelection(sceneDef, step, util),
                        blockOf(step), step.boolParam("particles", true));
                yield false;
            }
            case InstructionRegistry.WORLD_MODIFY_BLOCK -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                BlockPos blockPos = new BlockPos(pos[0], pos[1], pos[2]);
                String op = step.stringParam("op", "CYCLE_PROPERTY");
                String property = step.stringParam("property", "");
                String value = step.stringParam("value", "");
                BlockState target = op.equals("KEEP_PROPERTIES_CHANGE_BLOCK") ? blockOf(step) : null;
                scene.world().modifyBlock(blockPos,
                        state -> BlockProperties.apply(state, op, property, value, target),
                        step.boolParam("particles", false));
                yield false;
            }
            case InstructionRegistry.WORLD_CYCLE_BLOCK_PROPERTY -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                String property = step.stringParam("property", "");
                scene.world().modifyBlock(new BlockPos(pos[0], pos[1], pos[2]),
                        state -> BlockProperties.cycle(state, property), false);
                yield false;
            }
            case InstructionRegistry.WORLD_MODIFY_BLOCKS -> {
                String op = step.stringParam("op", "CYCLE_PROPERTY");
                String property = step.stringParam("property", "");
                String value = step.stringParam("value", "");
                BlockState target = op.equals("KEEP_PROPERTIES_CHANGE_BLOCK") ? blockOf(step) : null;
                scene.world().modifyBlocks(resolveSelection(sceneDef, step, util),
                        state -> BlockProperties.apply(state, op, property, value, target),
                        step.boolParam("particles", false));
                yield false;
            }
            case InstructionRegistry.WORLD_DESTROY_BLOCK -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                scene.world().destroyBlock(new BlockPos(pos[0], pos[1], pos[2]));
                yield false;
            }
            case InstructionRegistry.WORLD_BREAK_PROGRESS -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                scene.world().incrementBlockBreakingProgress(new BlockPos(pos[0], pos[1], pos[2]));
                yield false;
            }
            case InstructionRegistry.WORLD_TOGGLE_REDSTONE -> {
                scene.world().toggleRedstonePower(resolveSelection(sceneDef, step, util));
                yield false;
            }
            case InstructionRegistry.WORLD_SET_REDSTONE_POWER -> {
                int power = Math.max(0, Math.min(15, step.intParam("power", 15)));
                scene.world().modifyBlocks(resolveSelection(sceneDef, step, util),
                        state -> redstoneState(state, power), false);
                yield false;
            }
            case InstructionRegistry.WORLD_MODIFY_BE_NBT -> {
                Selection selection = resolveSelection(sceneDef, step, util);
                String snbt = step.stringParam("snbt", "");
                scene.world().modifyBlockEntityNBT(selection,
                        net.minecraft.world.level.block.entity.BlockEntity.class,
                        tag -> {
                            NbtEdits.apply(tag, step);
                            NbtEdits.applySnbt(tag, snbt);
                        },
                        step.boolParam("redraw", false));
                yield false;
            }
            case InstructionRegistry.WORLD_SET_KINETIC_SPEED -> {
                float rpm = (float) step.doubleParam("rpm", 8.0);
                Selection speedSelection = resolveSelection(sceneDef, step, util);
                create.world().setKineticSpeed(speedSelection, rpm);
                yield false;
            }
            case InstructionRegistry.WORLD_MULTIPLY_KINETIC_SPEED -> {
                float factor = (float) step.doubleParam("factor", 2.0);
                Selection speedSelection = resolveSelection(sceneDef, step, util);
                create.world().multiplyKineticSpeed(speedSelection, factor);
                yield false;
            }
            case InstructionRegistry.OVERLAY_TEXT -> {
                Vec3 anchor = VecParams.resolve(step, "pos", util, new double[]{2.5, 1.5, 2.5});
                int ticks = step.ticks > 0 ? step.ticks : 80;
                var builder = scene.overlay().showText(ticks);
                String text = step.stringParam("text", "");
                if (step.boolParam("shared", false)) {
                    builder.sharedText(text);
                } else {
                    builder.text(text);
                }
                if (step.boolParam("anchored", true)) {
                    builder.pointAt(anchor);
                    if (step.boolParam("placeNearTarget", true)) {
                        builder.placeNearTarget();
                    }
                } else {
                    builder.independent(step.intParam("independentY", 0));
                }
                builder.colored(paletteOf(step));
                if (step.keyframe || step.boolParam("keyframe", false)) {
                    builder.attachKeyFrame();
                }
                yield false;
            }
            case InstructionRegistry.OVERLAY_OUTLINE -> {
                Selection selection = resolveSelection(sceneDef, step, util);
                int ticks = step.ticks > 0 ? step.ticks : 60;
                String text = step.stringParam("text", "");
                if (text.isBlank()) {
                    scene.overlay().showOutline(paletteOf(step), step.stringParam("selection", "sel"), selection, ticks);
                } else {
                    var builder = scene.overlay().showOutlineWithText(selection, ticks)
                            .text(text)
                            .colored(paletteOf(step));
                    if (step.boolParam("placeNearTarget", false)) {
                        builder.placeNearTarget();
                    }
                    if (step.keyframe || step.boolParam("keyframe", true)) {
                        builder.attachKeyFrame();
                    }
                }
                yield false;
            }
            case InstructionRegistry.OVERLAY_LINE -> {
                Vec3 start = VecParams.resolve(step, "from", util, new double[]{0.5, 1.5, 0.5});
                Vec3 end = VecParams.resolve(step, "to", util, new double[]{2.5, 1.5, 2.5});
                int ticks = step.ticks > 0 ? step.ticks : 60;
                if (step.boolParam("big", false)) {
                    scene.overlay().showBigLine(paletteOf(step), start, end, ticks);
                } else {
                    scene.overlay().showLine(paletteOf(step), start, end, ticks);
                }
                yield false;
            }
            case InstructionRegistry.OVERLAY_CHASE_BOX -> {
                Vec3 from = VecParams.resolve(step, "from", util, new double[]{0.0, 0.0, 0.0});
                Vec3 to = VecParams.resolve(step, "to", util, new double[]{1.0, 1.0, 1.0});
                int ticks = step.ticks > 0 ? step.ticks : 60;
                scene.overlay().chaseBoundingBoxOutline(paletteOf(step),
                        step.stringParam("slot", "box"),
                        new net.minecraft.world.phys.AABB(from.x, from.y, from.z, to.x, to.y, to.z),
                        ticks);
                yield false;
            }
            case InstructionRegistry.OVERLAY_SCROLL_INPUT -> {
                Vec3 pos = VecParams.resolve(step, "pos", util, new double[]{2.5, 1.5, 2.5});
                int ticks = step.ticks > 0 ? step.ticks : 60;
                Direction side = directionOf(step);
                if (step.boolParam("centered", false)) {
                    scene.overlay().showCenteredScrollInput(BlockPos.containing(pos), side, ticks);
                } else {
                    scene.overlay().showScrollInput(pos, side, ticks);
                }
                yield false;
            }
            case InstructionRegistry.OVERLAY_REPEATER_INPUT -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                int ticks = step.ticks > 0 ? step.ticks : 60;
                scene.overlay().showRepeaterScrollInput(new BlockPos(pos[0], pos[1], pos[2]), ticks);
                yield false;
            }
            case InstructionRegistry.OVERLAY_FILTER_SLOT -> {
                Vec3 location = VecParams.resolve(step, "pos", util, new double[]{2.5, 1.5, 2.5});
                int ticks = step.ticks > 0 ? step.ticks : 60;
                String side = step.stringParam("side", "NONE").trim();
                Direction direction = side.equalsIgnoreCase("NONE") ? null
                        : Direction.byName(side.toLowerCase(java.util.Locale.ROOT));
                if (direction == null) {
                    scene.overlay().showFilterSlotInput(location, ticks);
                } else {
                    scene.overlay().showFilterSlotInput(location, direction, ticks);
                }
                yield false;
            }
            case InstructionRegistry.OVERLAY_CONTROLS -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                int ticks = step.ticks > 0 ? step.ticks : 60;
                var builder = scene.overlay().showControls(new Vec3(pos[0], pos[1], pos[2]),
                        pointingOf(step), ticks);
                switch (step.stringParam("click", "RIGHT").trim().toUpperCase(java.util.Locale.ROOT)) {
                    case "LEFT" -> builder.leftClick();
                    case "SCROLL" -> builder.scroll();
                    case "NONE" -> {
                    }
                    default -> builder.rightClick();
                }
                String item = step.stringParam("item", "").trim();
                if (!item.isEmpty()) {
                    net.minecraft.world.item.ItemStack stack = ItemStacks.parse(item);
                    if (!stack.isEmpty()) {
                        builder.withItem(stack);
                    }
                }
                switch (step.stringParam("modifier", "NONE").trim().toUpperCase(java.util.Locale.ROOT)) {
                    case "SNEAK" -> builder.whileSneaking();
                    case "CTRL" -> builder.whileCTRL();
                    default -> {
                    }
                }
                String icon = step.stringParam("icon", "").trim();
                if (!icon.isEmpty()) {
                    var element = ControlIcons.resolve(icon);
                    if (element != null) {
                        builder.showing(element);
                    }
                }
                yield false;
            }
            case InstructionRegistry.EFFECT_PARTICLES -> {
                Vec3 location = VecParams.resolve(step, "pos", util, new double[]{2.5, 1.5, 2.5});
                double[] motion = step.doubleArrayParam("motion", new double[]{0.0, 0.1, 0.0});
                float amount = (float) step.doubleParam("count", 1.0);
                int cycles = Math.max(1, step.intParam("cycles", 1));
                var options = particleOf(step);
                Vec3 motionVec = new Vec3(motion[0], motion[1], motion[2]);
                ParticleEmitter emitter = step.stringParam("emitter", "SIMPLE")
                        .equalsIgnoreCase("WITHIN_BLOCK_SPACE")
                                ? scene.effects().particleEmitterWithinBlockSpace(options, motionVec)
                                : scene.effects().simpleParticleEmitter(options, motionVec);
                scene.effects().emitParticles(location, emitter, amount, cycles);
                yield false;
            }
            case InstructionRegistry.EFFECT_INDICATE_REDSTONE -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                scene.effects().indicateRedstone(new BlockPos(pos[0], pos[1], pos[2]));
                yield false;
            }
            case InstructionRegistry.EFFECT_INDICATE_SUCCESS -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                scene.effects().indicateSuccess(new BlockPos(pos[0], pos[1], pos[2]));
                yield false;
            }
            case InstructionRegistry.EFFECT_REDSTONE_PARTICLES -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                scene.effects().createRedstoneParticles(new BlockPos(pos[0], pos[1], pos[2]),
                        intColor(step, "color", 0xFF0000), step.intParam("amount", 10));
                yield false;
            }
            case InstructionRegistry.WORLD_CREATE_ITEM_ENTITY -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                double[] motion = step.doubleArrayParam("motion", new double[]{0, 0, 0});
                net.minecraft.world.item.ItemStack stack = ItemStacks.parse(step.stringParam("item", ""));
                if (stack.isEmpty()) {
                    EasyPonders.LOGGER.warn("EasyPonders: createItemEntity in scene '{}' has no item; skipping",
                            sceneDef.id);
                } else {
                    storeLink(step, scene.world().createItemEntity(
                            new Vec3(pos[0], pos[1], pos[2]), new Vec3(motion[0], motion[1], motion[2]), stack),
                            links);
                }
                yield false;
            }
            case InstructionRegistry.WORLD_CREATE_ENTITY -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                float yaw = (float) step.doubleParam("yaw", 0.0);
                String nbt = step.stringParam("nbt", "");
                net.minecraft.world.entity.EntityType<?> entityType = entityTypeOf(step.stringParam("entityType", ""));
                if (entityType == null) {
                    EasyPonders.LOGGER.warn("EasyPonders: createEntity in scene '{}' has an unknown type; skipping",
                            sceneDef.id);
                } else {
                    storeLink(step, scene.world().createEntity(level -> {
                        net.minecraft.world.entity.Entity entity = entityType.create(level);
                        if (entity == null) {
                            return null;
                        }
                        entity.setPos(pos[0], pos[1], pos[2]);
                        entity.setYRot(yaw);
                        if (!nbt.isBlank()) {
                            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                            NbtEdits.applySnbt(tag, nbt);
                            entity.load(tag);
                        }
                        return entity;
                    }), links);
                }
                yield false;
            }
            case InstructionRegistry.WORLD_MODIFY_ENTITY -> {
                net.createmod.ponder.api.element.ElementLink<net.createmod.ponder.api.element.EntityElement>
                        link = linkOf(step, links);
                if (link != null) {
                    scene.world().modifyEntity(link, entity -> applyEntityOp(entity, step));
                }
                yield false;
            }
            case InstructionRegistry.WORLD_MODIFY_ENTITIES -> {
                String typeId = entityTypeFilter(step);
                scene.world().modifyEntities(net.minecraft.world.entity.Entity.class, entity -> {
                    if (matchesEntityType(entity, typeId)) {
                        applyEntityOp(entity, step);
                    }
                });
                yield false;
            }
            case InstructionRegistry.WORLD_MODIFY_ENTITIES_INSIDE -> {
                String typeId = entityTypeFilter(step);
                Selection area = resolveSelection(sceneDef, step, util);
                scene.world().modifyEntitiesInside(net.minecraft.world.entity.Entity.class, area, entity -> {
                    if (matchesEntityType(entity, typeId)) {
                        applyEntityOp(entity, step);
                    }
                });
                yield false;
            }
            case InstructionRegistry.SPECIAL_CREATE_BIRB -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                storeLink(step, create.special().createBirb(new Vec3(pos[0], pos[1], pos[2]), parrotPose(step)), links);
                yield false;
            }
            case InstructionRegistry.SPECIAL_CHANGE_BIRB_POSE -> {
                net.createmod.ponder.api.element.ElementLink<net.createmod.ponder.api.element.ParrotElement>
                        link = parrotLink(step, links);
                if (link != null) {
                    create.special().changeBirbPose(link, parrotPose(step));
                }
                yield false;
            }
            case InstructionRegistry.SPECIAL_MOVE_PARROT -> {
                net.createmod.ponder.api.element.ElementLink<net.createmod.ponder.api.element.ParrotElement>
                        link = parrotLink(step, links);
                if (link != null) {
                    double[] offset = step.doubleArrayParam("offset", new double[]{0, 1, 0});
                    create.special().moveParrot(link, new Vec3(offset[0], offset[1], offset[2]),
                            TimelineClock.animationTicks(step));
                }
                yield false;
            }
            case InstructionRegistry.SPECIAL_ROTATE_PARROT -> {
                net.createmod.ponder.api.element.ElementLink<net.createmod.ponder.api.element.ParrotElement>
                        link = parrotLink(step, links);
                if (link != null) {
                    create.special().rotateParrot(link, step.doubleParam("rx", 0.0),
                            step.doubleParam("ry", 90.0), step.doubleParam("rz", 0.0),
                            TimelineClock.animationTicks(step));
                }
                yield false;
            }
            case InstructionRegistry.SPECIAL_MOVE_POI -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                create.special().movePointOfInterest(new Vec3(pos[0], pos[1], pos[2]));
                yield false;
            }
            case InstructionRegistry.SPECIAL_CREATE_CART -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                storeLink(step, create.special().createCart(new Vec3(pos[0], pos[1], pos[2]),
                        (float) step.doubleParam("angle", 0.0),
                        cartConstructor(step.stringParam("cartType", "CHEST"))), links);
                yield false;
            }
            case InstructionRegistry.SPECIAL_ROTATE_CART -> {
                net.createmod.ponder.api.element.ElementLink<net.createmod.ponder.api.element.MinecartElement>
                        link = cartLink(step, links);
                if (link != null) {
                    create.special().rotateCart(link, (float) step.doubleParam("yRotation", 90.0),
                            TimelineClock.animationTicks(step));
                }
                yield false;
            }
            case InstructionRegistry.SPECIAL_MOVE_CART -> {
                net.createmod.ponder.api.element.ElementLink<net.createmod.ponder.api.element.MinecartElement>
                        link = cartLink(step, links);
                if (link != null) {
                    double[] offset = step.doubleArrayParam("offset", new double[]{0, 1, 0});
                    create.special().moveCart(link, new Vec3(offset[0], offset[1], offset[2]),
                            TimelineClock.animationTicks(step));
                }
                yield false;
            }
            case InstructionRegistry.SPECIAL_HIDE_ELEMENT -> {
                net.createmod.ponder.api.element.ElementLink<
                        net.createmod.ponder.api.element.AnimatedSceneElement> link =
                        animatedLink(sceneDef, step, links);
                if (link != null) {
                    create.special().hideElement(link, directionOf(step));
                }
                yield false;
            }
            case InstructionRegistry.CREATE_ROTATE_BEARING -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                create.world().rotateBearing(new BlockPos(pos[0], pos[1], pos[2]),
                        (float) step.doubleParam("angle", 90.0), TimelineClock.animationTicks(step));
                yield false;
            }
            case InstructionRegistry.CREATE_MOVE_PULLEY -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                create.world().movePulley(new BlockPos(pos[0], pos[1], pos[2]),
                        (float) step.doubleParam("distance", 1.0), TimelineClock.animationTicks(step));
                yield false;
            }
            case InstructionRegistry.CREATE_ANIMATE_BOGEY -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                create.world().animateBogey(new BlockPos(pos[0], pos[1], pos[2]),
                        (float) step.doubleParam("distance", 1.0), TimelineClock.animationTicks(step));
                yield false;
            }
            case InstructionRegistry.CREATE_MOVE_DEPLOYER -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                create.world().moveDeployer(new BlockPos(pos[0], pos[1], pos[2]),
                        (float) step.doubleParam("distance", 1.0), TimelineClock.animationTicks(step));
                yield false;
            }
            case InstructionRegistry.CREATE_CREATE_ITEM_ON_BELT -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                net.minecraft.world.item.ItemStack stack = ItemStacks.parse(step.stringParam("item", ""));
                if (!stack.isEmpty()) {
                    BlockPos beltPos = new BlockPos(pos[0], pos[1], pos[2]);
                    scene.addInstruction(ponderScene -> BeltChains.link(ponderScene.getWorld(),
                            java.util.List.of(beltPos)));
                    storeLink(step, create.world().createItemOnBelt(beltPos, directionOf(step), stack), links);
                }
                yield false;
            }
            case InstructionRegistry.CREATE_CREATE_ITEM_ON_BELT_LIKE -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                net.minecraft.world.item.ItemStack stack = ItemStacks.parse(step.stringParam("item", ""));
                if (!stack.isEmpty()) {
                    create.world().createItemOnBeltLike(new BlockPos(pos[0], pos[1], pos[2]),
                            directionOf(step), stack);
                }
                yield false;
            }
            case InstructionRegistry.CREATE_REMOVE_ITEMS_FROM_BELT -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                create.world().removeItemsFromBelt(new BlockPos(pos[0], pos[1], pos[2]));
                yield false;
            }
            case InstructionRegistry.CREATE_STALL_BELT_ITEM -> {
                net.createmod.ponder.api.element.ElementLink<
                        com.simibubi.create.foundation.ponder.element.BeltItemElement> link =
                        linkOf(step, links);
                if (link != null) {
                    create.world().stallBeltItem(link, step.boolParam("stalled", true));
                }
                yield false;
            }
            case InstructionRegistry.CREATE_CHANGE_BELT_ITEM -> {
                net.createmod.ponder.api.element.ElementLink<
                        com.simibubi.create.foundation.ponder.element.BeltItemElement> link =
                        linkOf(step, links);
                net.minecraft.world.item.ItemStack stack = ItemStacks.parse(step.stringParam("item", ""));
                if (link != null && !stack.isEmpty()) {
                    create.world().changeBeltItemTo(link, stack);
                }
                yield false;
            }
            case InstructionRegistry.CREATE_PROPAGATE_PIPE_CHANGE -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                create.world().propagatePipeChange(new BlockPos(pos[0], pos[1], pos[2]));
                yield false;
            }
            case InstructionRegistry.CREATE_SET_FILTER_DATA -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                net.minecraft.world.item.ItemStack stack = ItemStacks.parse(step.stringParam("item", ""));
                Class<? extends net.minecraft.world.level.block.entity.BlockEntity> beType = blockEntityClass(
                        step.stringParam("beType", ""));
                if (!stack.isEmpty() && beType != null) {
                    create.world().setFilterData(util.select().position(pos[0], pos[1], pos[2]), beType, stack);
                }
                yield false;
            }
            case InstructionRegistry.CREATE_INSTRUCT_ARM -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                net.minecraft.world.item.ItemStack stack = ItemStacks.parse(step.stringParam("item", ""));
                com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity.Phase phase =
                        armPhase(step.stringParam("phase", "SEARCH_INPUTS"));
                create.world().instructArm(new BlockPos(pos[0], pos[1], pos[2]), phase, stack,
                        step.intParam("targetPoint", 0));
                yield false;
            }
            case InstructionRegistry.CREATE_FLAP_FUNNEL -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                create.world().flapFunnel(new BlockPos(pos[0], pos[1], pos[2]),
                        step.boolParam("outward", true));
                yield false;
            }
            case InstructionRegistry.CREATE_SET_CRAFTING_RESULT -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                net.minecraft.world.item.ItemStack stack = ItemStacks.parse(step.stringParam("item", ""));
                if (!stack.isEmpty()) {
                    create.world().setCraftingResult(new BlockPos(pos[0], pos[1], pos[2]), stack);
                }
                yield false;
            }
            case InstructionRegistry.CREATE_CONNECT_CRAFTER_INVS -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                int[] pos2 = step.intArrayParam("pos2", new int[]{0, 1, 0});
                create.world().connectCrafterInvs(new BlockPos(pos[0], pos[1], pos[2]),
                        new BlockPos(pos2[0], pos2[1], pos2[2]));
                yield false;
            }
            case InstructionRegistry.CREATE_TOGGLE_CONTROLS -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                create.world().toggleControls(new BlockPos(pos[0], pos[1], pos[2]));
                yield false;
            }
            case InstructionRegistry.CREATE_ANIMATE_TRAIN_STATION -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                create.world().animateTrainStation(new BlockPos(pos[0], pos[1], pos[2]),
                        step.boolParam("trainPresent", true));
                yield false;
            }
            case InstructionRegistry.CREATE_CHANGE_SIGNAL_STATE -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                create.world().changeSignalState(new BlockPos(pos[0], pos[1], pos[2]),
                        signalState(step.stringParam("state", "GREEN")));
                yield false;
            }
            case InstructionRegistry.CREATE_CONDUCTOR_BLAZE -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                create.world().conductorBlaze(new BlockPos(pos[0], pos[1], pos[2]),
                        step.boolParam("conductor", true));
                yield false;
            }
            case InstructionRegistry.CREATE_SET_DISPLAY_BOARD_TEXT -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                String text = step.stringParam("text", "");
                net.minecraft.network.chat.Component component = step.boolParam("translatable", false)
                        ? net.minecraft.network.chat.Component.translatable(text)
                        : net.minecraft.network.chat.Component.literal(text);
                create.world().setDisplayBoardText(new BlockPos(pos[0], pos[1], pos[2]),
                        step.intParam("line", 0), component);
                yield false;
            }
            case InstructionRegistry.CREATE_DYE_DISPLAY_BOARD -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                create.world().dyeDisplayBoard(new BlockPos(pos[0], pos[1], pos[2]),
                        step.intParam("line", 0), dyeColor(step.stringParam("color", "WHITE")));
                yield false;
            }
            case InstructionRegistry.CREATE_FLASH_DISPLAY_LINK -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                create.world().flashDisplayLink(new BlockPos(pos[0], pos[1], pos[2]));
                yield false;
            }
            case InstructionRegistry.CREATE_BIRB_ON_TURNTABLE -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                storeLink(step, create.special().birbOnTurntable(new BlockPos(pos[0], pos[1], pos[2])), links);
                yield false;
            }
            case InstructionRegistry.CREATE_BIRB_ON_SPINNY_SHAFT -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                storeLink(step, create.special().birbOnSpinnyShaft(new BlockPos(pos[0], pos[1], pos[2])), links);
                yield false;
            }
            case InstructionRegistry.CREATE_CONDUCTOR_BIRB -> {
                net.createmod.ponder.api.element.ElementLink<
                        net.createmod.ponder.api.element.ParrotElement> link = parrotLink(step, links);
                if (link != null) {
                    create.special().conductorBirb(link, step.boolParam("conductor", true));
                }
                yield false;
            }
            case InstructionRegistry.CREATE_SUPER_GLUE -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                create.effects().superGlue(new BlockPos(pos[0], pos[1], pos[2]), directionOf(step),
                        step.boolParam("fullBlock", true));
                yield false;
            }
            case InstructionRegistry.CREATE_ROTATION_SPEED_INDICATOR -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                create.effects().rotationSpeedIndicator(new BlockPos(pos[0], pos[1], pos[2]));
                yield false;
            }
            case InstructionRegistry.CREATE_ROTATION_DIRECTION_INDICATOR -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                create.effects().rotationDirectionIndicator(new BlockPos(pos[0], pos[1], pos[2]));
                yield false;
            }
            case InstructionRegistry.CUSTOM_CALLBACK -> {
                String id = step.stringParam("id", "").trim();
                StepCallbacks.Callback callback = StepCallbacks.get(id);
                if (callback == null) {
                    EasyPonders.LOGGER.warn("EasyPonders: custom.callback '{}' in scene '{}' is not registered; "
                            + "skipping", id, sceneDef.id);
                } else {
                    String args = step.stringParam("args", "");
                    scene.addInstruction(ponderScene -> callback.run().accept(ponderScene, args));
                }
                yield false;
            }
            case InstructionRegistry.CUSTOM_RAW_JAVA -> {
                EasyPonders.LOGGER.info("EasyPonders: custom.rawJava in scene '{}' is export-only; "
                        + "nothing is run at preview time", sceneDef.id);
                yield false;
            }
            case InstructionRegistry.FLOW_BARRIER -> false;
            case InstructionRegistry.FLOW_REPEAT -> false;
            case InstructionRegistry.FLOW_CALL -> {
                EasyPonders.LOGGER.warn("EasyPonders: flow.call to macro '{}' in scene '{}' was not expanded",
                        step.stringParam("macro", ""), sceneDef.id);
                yield false;
            }
            case InstructionRegistry.CUSTOM_INSTRUCTION -> {
                String mod = step.stringParam("mod", "").trim();
                if (!CustomInstruction.modLoaded(mod)) {
                    EasyPonders.LOGGER.warn("EasyPonders: custom.instruction in scene '{}' requires mod '{}'; "
                            + "skipping", sceneDef.id, mod);
                    yield false;
                }
                Class<?> type = CustomInstruction.resolveClass(step.stringParam("class", ""));
                if (type == null) {
                    yield false;
                }
                net.createmod.ponder.foundation.instruction.PonderInstruction instruction =
                        CustomInstruction.construct(type, CustomInstruction.parse(step), util, sceneDef);
                if (instruction != null) {
                    scene.addInstruction(instruction);
                }
                yield false;
            }
            case InstructionRegistry.DEBUG_SCHEMATIC -> {
                scene.debug().debugSchematic();
                yield false;
            }
            case InstructionRegistry.CUSTOM_IMPORTED -> {
                net.multyfora.easyponders.ponder.importer.ImportedReplay.play(sceneDef, step, scene, links);
                yield false;
            }
            default -> {
                EasyPonders.LOGGER.warn("EasyPonders: unknown step type '{}'; skipping", step.type);
                yield false;
            }
        };
    }

    private static boolean playShow(ProjectModel.SceneDef sceneDef, Step step, SceneBuilder scene,
            SceneBuildingUtil util, boolean independent,
            java.util.Map<String, net.createmod.ponder.api.element.ElementLink<?>> links) {
        Selection selection = resolveSelection(sceneDef, step, util);
        Direction direction = directionOf(step);
        if (independent) {
            var link = scene.world().showIndependentSection(selection, direction);
            String name = ElementLinks.produced(step);
            if (name != null) {
                links.put(name, link);
            }
        } else {
            scene.world().showSection(selection, direction);
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static net.createmod.ponder.api.element.ElementLink<
            net.createmod.ponder.api.element.WorldSectionElement> sectionLink(
            ProjectModel.SceneDef sceneDef, Step step,
            java.util.Map<String, net.createmod.ponder.api.element.ElementLink<?>> links) {
        return linkOf(step, links);
    }

    @SuppressWarnings("unchecked")
    private static <T extends net.createmod.ponder.api.element.PonderElement>
            net.createmod.ponder.api.element.ElementLink<T> linkOf(Step step,
            java.util.Map<String, net.createmod.ponder.api.element.ElementLink<?>> links) {
        String name = ElementLinks.consumed(step);
        if (name == null) {
            EasyPonders.LOGGER.warn("EasyPonders: {} has no target link; skipping", step.type);
            return null;
        }
        net.createmod.ponder.api.element.ElementLink<?> link = links.get(name);
        if (link == null) {
            EasyPonders.LOGGER.warn("EasyPonders: {} references link '{}' which has not been produced yet; skipping",
                    step.type, name);
            return null;
        }
        return (net.createmod.ponder.api.element.ElementLink<T>) link;
    }

    private static net.createmod.ponder.api.element.ElementLink<
            net.createmod.ponder.api.element.ParrotElement> parrotLink(Step step,
            java.util.Map<String, net.createmod.ponder.api.element.ElementLink<?>> links) {
        return linkOf(step, links);
    }

    private static net.createmod.ponder.api.element.ElementLink<
            net.createmod.ponder.api.element.MinecartElement> cartLink(Step step,
            java.util.Map<String, net.createmod.ponder.api.element.ElementLink<?>> links) {
        return linkOf(step, links);
    }

    private static net.createmod.ponder.api.element.ElementLink<
            net.createmod.ponder.api.element.AnimatedSceneElement> animatedLink(
            ProjectModel.SceneDef sceneDef, Step step,
            java.util.Map<String, net.createmod.ponder.api.element.ElementLink<?>> links) {
        return linkOf(step, links);
    }

    private static void storeLink(Step step, net.createmod.ponder.api.element.ElementLink<?> link,
            java.util.Map<String, net.createmod.ponder.api.element.ElementLink<?>> links) {
        String name = ElementLinks.produced(step);
        if (name != null) {
            links.put(name, link);
        }
    }

    private static void applyEntityOp(net.minecraft.world.entity.Entity entity, Step step) {
        String op = step.stringParam("op", "DISCARD").toUpperCase(java.util.Locale.ROOT);
        switch (op) {
            case "SET_MOTION" -> {
                double[] motion = step.doubleArrayParam("motion", new double[]{0, 0, 0});
                entity.setDeltaMovement(motion[0], motion[1], motion[2]);
            }
            case "TELEPORT" -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{0, 0, 0});
                entity.setPos(pos[0], pos[1], pos[2]);
            }
            case "SET_NBT" -> {
                String snbt = step.stringParam("nbt", "");
                if (!snbt.isBlank()) {
                    net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                    NbtEdits.applySnbt(tag, snbt);
                    entity.load(tag);
                }
            }
            default -> entity.discard();
        }
    }

    private static net.minecraft.world.entity.EntityType<?> entityTypeOf(String raw) {
        String id = raw == null || raw.isBlank() ? "" : raw.trim();
        if (!id.contains(":")) {
            id = "minecraft:" + id;
        }
        net.minecraft.resources.ResourceLocation key = net.minecraft.resources.ResourceLocation.tryParse(id);
        return key == null ? null : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(key);
    }

    private static String entityTypeFilter(Step step) {
        String raw = step.stringParam("entityType", "ANY").trim();
        if (raw.isEmpty() || raw.equalsIgnoreCase("any")) {
            return "";
        }
        return raw.contains(":") ? raw : "minecraft:" + raw;
    }

    private static boolean matchesEntityType(net.minecraft.world.entity.Entity entity, String typeId) {
        if (typeId.isEmpty()) {
            return true;
        }
        net.minecraft.resources.ResourceLocation key =
                net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return key != null && key.toString().equals(typeId);
    }

    private static java.util.function.Supplier<net.createmod.ponder.api.element.ParrotPose> parrotPose(Step step) {
        return switch (step.stringParam("pose", "FACE_POINT_OF_INTEREST")
                .trim().toUpperCase(java.util.Locale.ROOT)) {
            case "FACE_CURSOR" -> net.createmod.ponder.api.element.ParrotPose.FaceCursorPose::new;
            case "FLAPPY" -> net.createmod.ponder.api.element.ParrotPose.FlappyPose::new;
            case "DANCE" -> net.createmod.ponder.api.element.ParrotPose.DancePose::new;
            case "SPIN_ON_COMPONENT" -> {
                int[] p = step.intArrayParam("componentPos", new int[]{0, 1, 0});
                BlockPos component = new BlockPos(p[0], p[1], p[2]);
                yield () -> new com.simibubi.create.foundation.ponder.CreateSceneBuilder.SpecialInstructions
                        .ParrotSpinOnComponentPose(component);
            }
            default -> net.createmod.ponder.api.element.ParrotPose.FacePointOfInterestPose::new;
        };
    }

    private static net.createmod.ponder.api.element.MinecartElement.MinecartConstructor cartConstructor(String type) {
        return switch (type == null ? "" : type.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "MINECART" -> net.minecraft.world.entity.vehicle.Minecart::new;
            case "FURNACE" -> net.minecraft.world.entity.vehicle.MinecartFurnace::new;
            case "HOPPER" -> net.minecraft.world.entity.vehicle.MinecartHopper::new;
            case "TNT" -> net.minecraft.world.entity.vehicle.MinecartTNT::new;
            case "COMMAND_BLOCK" -> net.minecraft.world.entity.vehicle.MinecartCommandBlock::new;
            case "SPAWNER" -> net.minecraft.world.entity.vehicle.MinecartSpawner::new;
            default -> net.minecraft.world.entity.vehicle.MinecartChest::new;
        };
    }

    @SuppressWarnings("unchecked")
    private static Class<? extends net.minecraft.world.level.block.entity.BlockEntity> blockEntityClass(String name) {
        if (name == null || name.isBlank()) {
            return net.minecraft.world.level.block.entity.BlockEntity.class;
        }
        try {
            return (Class<? extends net.minecraft.world.level.block.entity.BlockEntity>) Class.forName(name.trim());
        } catch (ClassNotFoundException | LinkageError e) {
            EasyPonders.LOGGER.warn("EasyPonders: unknown block-entity class '{}'; using BlockEntity", name);
            return net.minecraft.world.level.block.entity.BlockEntity.class;
        }
    }

    private static com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity.Phase armPhase(String name) {
        try {
            return com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity.Phase.valueOf(
                    name.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity.Phase.SEARCH_INPUTS;
        }
    }

    private static com.simibubi.create.content.trains.signal.SignalBlockEntity.SignalState signalState(String name) {
        try {
            return com.simibubi.create.content.trains.signal.SignalBlockEntity.SignalState.valueOf(
                    name.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return com.simibubi.create.content.trains.signal.SignalBlockEntity.SignalState.GREEN;
        }
    }

    private static net.minecraft.world.item.DyeColor dyeColor(String name) {
        try {
            return net.minecraft.world.item.DyeColor.valueOf(name.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return net.minecraft.world.item.DyeColor.WHITE;
        }
    }

    private static Selection resolveSelection(ProjectModel.SceneDef sceneDef, Step step, SceneBuildingUtil util) {
        String name = step.stringParam("selection", "");
        SelectionDef def = sceneDef.resolvedSelection(name);
        if (def == null) {
            if (!name.isBlank()) {
                EasyPonders.LOGGER.warn("EasyPonders: unknown selection '{}' in scene '{}'; using everywhere",
                        name, sceneDef.id);
            }
            return util.select().everywhere();
        }
        if (!name.isBlank() && sceneDef.selectionByName(name) == null) {
            EasyPonders.LOGGER.warn("EasyPonders: unknown selection '{}' in scene '{}'; using '{}'",
                    name, sceneDef.id, def.name);
        }
        Selection selection = resolveKind(sceneDef, def, util, 0);
        if (def.isBase()) {
            for (SelectionDef other : sceneDef.selections) {
                if (other != def) {
                    selection = selection.substract(resolveKind(sceneDef, other, util, 0));
                }
            }
        }
        return selection;
    }

    static Selection resolveKind(SelectionDef def, SceneBuildingUtil util) {
        return resolveKind(null, def, util, 0);
    }

    static Selection resolveKind(ProjectModel.SceneDef scene, SelectionDef def, SceneBuildingUtil util, int depth) {
        if (depth > 16) {
            EasyPonders.LOGGER.warn("EasyPonders: selection '{}' composes itself; using everywhere", def.name);
            return util.select().everywhere();
        }
        var select = util.select();
        return switch (def.kind) {
            case "everywhere" -> select.everywhere();
            case "position" -> {
                int[] pos = intArray(def.params, "pos", new int[]{0, 1, 0});
                yield select.position(pos[0], pos[1], pos[2]);
            }
            case "fromTo" -> {
                int[] from = intArray(def.params, "from", new int[]{0, 0, 0});
                int[] to = intArray(def.params, "to", new int[]{1, 1, 1});
                yield select.fromTo(from[0], from[1], from[2], to[0], to[1], to[2]);
            }
            case "column" -> select.column(intProp(def, "x", 0), intProp(def, "z", 0));
            case "layer" -> select.layer(intProp(def, "layer", 1));
            case "layers" -> {
                int from = intProp(def, "from", 1);
                int to = intProp(def, "to", 1);
                yield select.layers(from, layersHeight(from, to));
            }
            case "layersFrom" -> select.layersFrom(intProp(def, "from", 1));
            case "cuboid" -> {
                int[] pos = intArray(def.params, "pos", new int[]{0, 0, 0});
                int[] size = intArray(def.params, "size", new int[]{1, 1, 1});
                int[] span = SelectionDef.cuboidSpan(size);
                yield select.cuboid(new BlockPos(pos[0], pos[1], pos[2]),
                        new net.minecraft.core.Vec3i(span[0], span[1], span[2]));
            }
            case "compose" -> composeSelection(scene, def, util, depth);
            default -> {
                EasyPonders.LOGGER.warn("EasyPonders: unknown selection kind '{}'; using layersFrom(1)", def.kind);
                yield select.layersFrom(1);
            }
        };
    }

    private static Selection composeSelection(ProjectModel.SceneDef scene, SelectionDef def,
            SceneBuildingUtil util, int depth) {
        String base = def.baseName();
        SelectionDef baseDef = scene == null ? null : scene.selectionByName(base);
        Selection result = baseDef == null
                ? util.select().everywhere()
                : resolveKind(scene, baseDef, util, depth + 1).copy();
        for (var element : def.opsArray()) {
            if (!element.isJsonObject()) {
                continue;
            }
            var op = element.getAsJsonObject();
            String kind = op.has("op") ? op.get("op").getAsString() : "ADD";
            String name = op.has("selection") ? op.get("selection").getAsString() : "";
            SelectionDef other = scene == null ? null : scene.selectionByName(name);
            if (other == null) {
                continue;
            }
            Selection resolved = resolveKind(scene, other, util, depth + 1);
            result = "SUBTRACT".equalsIgnoreCase(kind) ? result.substract(resolved) : result.add(resolved);
        }
        return result;
    }

    public static int layersHeight(int from, int to) {
        return Math.max(1, to - from + 1);
    }

    private static int intProp(SelectionDef def, String name, int fallback) {
        try {
            if (def.params.has(name) && def.params.get(name).isJsonPrimitive()) {
                return def.params.get(name).getAsInt();
            }
        } catch (NumberFormatException | UnsupportedOperationException ignored) {
        }
        return fallback;
    }

    private static int[] intArray(com.google.gson.JsonObject params, String name, int[] fallback) {
        try {
            if (params.has(name) && params.get(name).isJsonArray()) {
                var array = params.getAsJsonArray(name);
                int[] result = new int[array.size()];
                for (int i = 0; i < array.size(); i++) {
                    result[i] = array.get(i).getAsInt();
                }
                return result;
            }
        } catch (NumberFormatException | UnsupportedOperationException ignored) {
        }
        return fallback;
    }

    private static Direction directionOf(Step step) {
        Direction direction = Direction.byName(
                step.stringParam("direction", "UP").toLowerCase(java.util.Locale.ROOT));
        return direction != null ? direction : Direction.UP;
    }

    public static int intColor(Step step, String name, int fallback) {
        String raw = step.stringParam(name, "").trim();
        if (raw.isEmpty()) {
            return fallback;
        }
        try {
            if (raw.startsWith("#")) {
                return (int) Long.parseLong(raw.substring(1), 16);
            }
            if (raw.startsWith("0x") || raw.startsWith("0X")) {
                return (int) Long.parseLong(raw.substring(2), 16);
            }
            return (int) Long.parseLong(raw);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static BlockState redstoneState(BlockState state, int power) {
        if (state.hasProperty(BlockStateProperties.POWER)) {
            state = state.setValue(BlockStateProperties.POWER, power);
        }
        if (state.hasProperty(BlockStateProperties.POWERED)) {
            state = state.setValue(BlockStateProperties.POWERED, power > 0);
        }
        if (state.hasProperty(BlockStateProperties.LIT)) {
            state = state.setValue(BlockStateProperties.LIT, power > 0);
        }
        return state;
    }

    private static PonderPalette paletteOf(Step step) {
        try {
            return PonderPalette.valueOf(
                    step.stringParam("color", "FAST").toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return PonderPalette.FAST;
        }
    }

    private static Pointing pointingOf(Step step) {
        try {
            return Pointing.valueOf(
                    step.stringParam("pointing", "DOWN").toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Pointing.DOWN;
        }
    }

    private static BlockState blockOf(Step step) {
        return BlockStates.parse(step.stringParam("block", "minecraft:stone"));
    }

    private static ParticleOptions particleOf(Step step) {
        return Particles.parse(step.stringParam("particle", "minecraft:smoke"));
    }
}
