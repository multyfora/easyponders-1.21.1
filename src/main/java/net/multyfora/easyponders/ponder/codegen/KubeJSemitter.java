package net.multyfora.easyponders.ponder.codegen;

import net.multyfora.easyponders.ponder.AnchorIds;
import net.multyfora.easyponders.ponder.InstructionRegistry;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.SchematicStore;
import net.multyfora.easyponders.ponder.Step;
import net.multyfora.easyponders.ponder.StoryboardCompiler;

public final class KubeJSemitter {
    private KubeJSemitter() {
    }

    public static String fileNameFor(ProjectModel project) {
        String anchor = project.anchorItem.replace(':', '_').replace('/', '_');
        return "ponder_" + Codegen.javaIdent(anchor, "export") + ".js";
    }

    static String jsSceneId(ProjectModel project, ProjectModel.SceneDef scene) {
        String anchorPath = project.anchorItem.contains(":")
                ? project.anchorItem.substring(project.anchorItem.indexOf(':') + 1)
                : project.anchorItem;
        return Codegen.javaIdent(anchorPath + "_" + scene.id, "scene")
                .toLowerCase(java.util.Locale.ROOT);
    }

    private static java.util.Map<ProjectModel.SceneDef, String> sceneIds(ProjectModel project) {
        java.util.Map<ProjectModel.SceneDef, String> ids = new java.util.LinkedHashMap<>();
        java.util.Set<String> taken = new java.util.LinkedHashSet<>();
        for (ProjectModel.SceneDef scene : project.scenes) {
            String base = jsSceneId(project, scene);
            String unique = base;
            int counter = 2;
            while (!taken.add(unique)) {
                unique = base + "_" + counter++;
            }
            ids.put(scene, unique);
        }
        return ids;
    }

    static String jsStructure(ProjectModel.SceneDef scene) {
        String ref = scene.schematic == null ? "" : scene.schematic.trim();
        if (ref.isEmpty()) {
            return "kubejs:" + JavaEmitter.exportedSchematic(scene);
        }
        String path = SchematicStore.safePath(ref);
        if (path == null) {
            return "";
        }
        path = path.toLowerCase(java.util.Locale.ROOT);
        if (!path.matches("[a-z0-9/._-]+")) {
            return "";
        }
        return "kubejs:" + path;
    }

    public static String emit(ProjectModel project) {
        StringBuilder out = new StringBuilder();
        StringBuilder body = new StringBuilder();
        body.append("Ponder.registry((event) => {\n");
        body.append("  event.create(").append(Codegen.jsString(AnchorIds.normalize(project.anchorItem))).append(")\n");
        java.util.Map<ProjectModel.SceneDef, String> sceneIds = sceneIds(project);
        for (ProjectModel.SceneDef scene : project.scenes) {
            emitScene(project, scene, sceneIds, body);
        }
        body.append("});\n");
        StringBuilder classes = new StringBuilder();
        for (String[] entry : JS_CLASSES) {
            if (body.indexOf(entry[0] + ".") >= 0 || body.indexOf("new " + entry[0] + "(") >= 0
                    || body.indexOf(", " + entry[0] + ", ") >= 0) {
                classes.append("  const ").append(entry[0]).append(" = Java.loadClass(\"")
                        .append(entry[1]).append("\");\n");
            }
        }
        body.insert(body.indexOf("\n") + 1, classes);
        if (usesCreate(body, 0)) {
            body.insert(body.indexOf("\n") + 1, "  const CreateSceneBuilder = Java.loadClass("
                    + "\"com.simibubi.create.foundation.ponder.CreateSceneBuilder\");\n");
        }
        return out.append(body).toString();
    }

    private static void emitScene(ProjectModel project, ProjectModel.SceneDef scene0,
            java.util.Map<ProjectModel.SceneDef, String> sceneIds, StringBuilder out) {
        ProjectModel.SceneDef scene = net.multyfora.easyponders.ponder.SceneNormalizer.normalize(scene0, project.macros);
        String structure = jsStructure(scene);
        out.append("    .scene(").append(Codegen.jsString(sceneIds.get(scene0))).append(", ")
                .append(Codegen.jsString(scene.titleFallback.isBlank() ? scene.id : scene.titleFallback));
        if (!structure.isEmpty()) {
            out.append(", ").append(Codegen.jsString(structure));
        }
        out.append(", (scene, util) => {\n");
        int bodyStart = out.length();
        int[] base = scene.basePlate != null && scene.basePlate.length == 3
                ? scene.basePlate : new int[]{0, 0, 5};
        out.append("      scene.configureBasePlate(").append(base[0]).append(", ")
                .append(base[1]).append(", ").append(base[2]).append(");\n");
        if (StoryboardCompiler.needsBasePlate(scene)) {
            out.append("      scene.showBasePlate();\n");
        }
        if (Codegen.needsAutoReveal(scene)) {
            out.append("      scene.showStructure();\n");
        }
        java.util.Map<String, String> locals = Codegen.selectionLocals(scene);
        for (String name : Codegen.usedSelections(scene)) {
            out.append("      const ").append(locals.getOrDefault(name, Codegen.javaIdent(name, "sel"))).append(" = ")
                    .append(Codegen.selectJs(scene, selectionStep(name))).append(";\n");
        }
        boolean finished = false;
        for (Step step : scene.steps) {
            if (!step.enabled) {
                continue;
            }
            boolean hideNoOp = InstructionRegistry.WORLD_HIDE_SECTION.equals(step.type)
                    && StoryboardCompiler.hideHasNothingToHide(scene, step);
            if (!hideNoOp) {
                finished |= emitStep(scene, step, out);
            }
            int block = Codegen.waitTicks(step);
            if (block > 0) {
                out.append("      scene.idle(").append(block).append(");\n");
            }
        }
        if (!finished && scene.autoFinish) {
            out.append("      scene.markAsFinished();\n");
        }
        if (usesCreate(out, bodyStart)) {
            out.insert(bodyStart, "      const create = new CreateSceneBuilder(scene);\n");
        }
        out.append("    })\n");
    }

    private static final String CREATE_LOCAL = "create.world";
    private static final String CREATE_EFFECTS = "create.effects";
    private static final String CREATE_SPECIAL = "create.special";

    private static final String[][] JS_CLASSES = {
            {"RotateSceneInstruction", "net.createmod.ponder.foundation.instruction.RotateSceneInstruction"},
            {"BlockEntity", "net.minecraft.world.level.block.entity.BlockEntity"},
            {"ArmPhase", "com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity$Phase"},
            {"SignalState", "com.simibubi.create.content.trains.signal.SignalBlockEntity$SignalState"},
            {"DyeColor", "net.minecraft.world.item.DyeColor"},
            {"AllIcons", "com.simibubi.create.foundation.gui.AllIcons"},
    };

    private static final java.util.Set<String> LINK_PRODUCERS = java.util.Set.of(
            InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION,
            InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION_IMMEDIATELY,
            InstructionRegistry.WORLD_MAKE_SECTION_INDEPENDENT,
            InstructionRegistry.WORLD_CREATE_ITEM_ENTITY,
            InstructionRegistry.CREATE_CREATE_ITEM_ON_BELT,
            InstructionRegistry.CREATE_BIRB_ON_TURNTABLE,
            InstructionRegistry.CREATE_BIRB_ON_SPINNY_SHAFT);

    private static boolean usesCreate(StringBuilder out, int from) {
        return out.indexOf(CREATE_LOCAL, from) >= 0 || out.indexOf(CREATE_EFFECTS, from) >= 0
                || out.indexOf(CREATE_SPECIAL, from) >= 0;
    }

    private static String linkRef(ProjectModel.SceneDef scene, Step step) {
        String name = net.multyfora.easyponders.ponder.ElementLinks.consumed(step);
        if (name == null || scene == null || scene.steps == null) {
            return null;
        }
        for (Step candidate : scene.steps) {
            if (candidate == step) {
                return null;
            }
            if (candidate.enabled && LINK_PRODUCERS.contains(candidate.type)
                    && name.equals(net.multyfora.easyponders.ponder.ElementLinks.produced(candidate))) {
                return Codegen.linkLocals(scene).get(name);
            }
        }
        return null;
    }

    private static String missingLink(String call) {
        return "// " + call + ": the target link is missing or was not exported.\n";
    }

    private static String declare(ProjectModel.SceneDef scene, Step step) {
        String local = Codegen.linkLocal(scene, step);
        return local == null ? "" : "const " + local + " = ";
    }

    private static String itemJs(String raw) {
        if (net.multyfora.easyponders.ponder.ItemStacks.isSnbt(raw)) {
            return "Item.of(" + Codegen.jsString(raw.trim()) + ")";
        }
        String id = net.multyfora.easyponders.ponder.ItemStacks.id(raw);
        int count = net.multyfora.easyponders.ponder.ItemStacks.count(raw);
        return "Item.of(" + Codegen.jsString(id.contains(":") ? id : "minecraft:" + id)
                + (count > 1 ? ", " + count : "") + ")";
    }

    private static String blockPos(int[] pos) {
        return "new BlockPos(" + pos[0] + ", " + pos[1] + ", " + pos[2] + ")";
    }

    private static Step selectionStep(String name) {
        Step step = new Step(InstructionRegistry.WORLD_SHOW_SECTION);
        step.params.addProperty("selection", name);
        return step;
    }

    public static String stepJs(ProjectModel.SceneDef scene, Step step) {
        StringBuilder out = new StringBuilder();
        emitStep(scene, step, out);
        return out.toString().stripTrailing();
    }

    private static boolean emitStep(ProjectModel.SceneDef scene, Step step, StringBuilder out) {
        String indent = "      ";
        if (step.type == null) {
            out.append(indent).append("// TODO: unknown step type null\n");
            return false;
        }
        switch (step.type) {
            case InstructionRegistry.SCENE_SHOW_BASE_PLATE -> out.append(indent).append("scene.showBasePlate();\n");
            case InstructionRegistry.SCENE_CONFIGURE_BASE_PLATE -> out.append(indent)
                    .append("scene.configureBasePlate(").append(step.intParam("x", 0)).append(", ")
                    .append(step.intParam("z", 0)).append(", ").append(step.intParam("size", 5)).append(");\n");
            case InstructionRegistry.SCENE_IDLE -> {
                int ticks = step.ticks > 0 ? step.ticks : step.intParam("ticks", 20);
                out.append(indent).append("scene.idle(").append(Math.max(1, ticks)).append(");\n");
            }
            case InstructionRegistry.SCENE_IDLE_SECONDS ->
                out.append(indent).append("scene.idleSeconds(").append(Math.max(1, step.intParam("seconds", 1))).append(");\n");
            case InstructionRegistry.SCENE_KEYFRAME -> out.append(indent).append("scene.addKeyframe();\n");
            case InstructionRegistry.SCENE_LAZY_KEYFRAME -> out.append(indent).append("scene.addLazyKeyframe();\n");
            case InstructionRegistry.SCENE_ROTATE_CAMERA_Y -> {
                double degrees;
                try {
                    degrees = Double.parseDouble(step.stringParam("degrees", "90"));
                } catch (NumberFormatException e) {
                    degrees = 90;
                }
                out.append(indent).append("scene.rotateCameraY(").append(Codegen.num(degrees)).append(");\n");
            }
            case InstructionRegistry.SCENE_MARK_FINISHED -> {
                out.append(indent).append("scene.markAsFinished();\n");
                return true;
            }
            case InstructionRegistry.SCENE_NEXT_UP ->
                out.append(indent).append("scene.setNextUpEnabled(")
                        .append(step.boolParam("enabled", true)).append(");\n");
            case InstructionRegistry.SCENE_ROTATE_CAMERA -> {
                out.append(indent).append("scene.addInstruction(new RotateSceneInstruction(")
                        .append(Codegen.num(step.doubleParam("x", 0.0))).append(", ")
                        .append(Codegen.num(step.doubleParam("y", 0.0))).append(", ")
                        .append(step.boolParam("relative", true)).append("));\n");
            }
            case InstructionRegistry.WORLD_SHOW_SECTION,
                 InstructionRegistry.WORLD_HIDE_SECTION -> {
                String call = step.type.equals(InstructionRegistry.WORLD_SHOW_SECTION) ? "showSection" : "hideSection";
                out.append(indent).append("scene.world.").append(call).append("(")
                        .append(selRef(scene, step)).append(", Facing.").append(Codegen.direction(step)).append(");\n");
            }
            case InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION -> out.append(indent)
                    .append(declare(scene, step)).append("scene.world.showIndependentSection(")
                    .append(selRef(scene, step)).append(", Facing.").append(Codegen.direction(step)).append(");\n");
            case InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION_IMMEDIATELY,
                 InstructionRegistry.WORLD_MAKE_SECTION_INDEPENDENT -> {
                String call = step.type.equals(InstructionRegistry.WORLD_MAKE_SECTION_INDEPENDENT)
                        ? "makeSectionIndependent" : "showIndependentSectionImmediately";
                out.append(indent).append(declare(scene, step)).append("scene.world.").append(call).append("(")
                        .append(selRef(scene, step)).append(");\n");
            }
            case InstructionRegistry.WORLD_HIDE_INDEPENDENT_SECTION,
                 InstructionRegistry.WORLD_MOVE_SECTION,
                 InstructionRegistry.WORLD_ROTATE_SECTION,
                 InstructionRegistry.WORLD_CONFIGURE_CENTER_OF_ROTATION,
                 InstructionRegistry.WORLD_CONFIGURE_STABILIZATION,
                 InstructionRegistry.WORLD_SHOW_SECTION_AND_MERGE,
                 InstructionRegistry.WORLD_GLUE_BLOCK_ONTO -> {
                String call = switch (step.type) {
                    case InstructionRegistry.WORLD_HIDE_INDEPENDENT_SECTION -> "hideIndependentSection";
                    case InstructionRegistry.WORLD_MOVE_SECTION -> "moveSection";
                    case InstructionRegistry.WORLD_ROTATE_SECTION -> "rotateSection";
                    case InstructionRegistry.WORLD_CONFIGURE_CENTER_OF_ROTATION -> "configureCenterOfRotation";
                    case InstructionRegistry.WORLD_CONFIGURE_STABILIZATION -> "configureStabilization";
                    case InstructionRegistry.WORLD_SHOW_SECTION_AND_MERGE -> "showSectionAndMerge";
                    default -> "glueBlockOnto";
                };
                String local = linkRef(scene, step);
                if (local == null) {
                    out.append(indent).append(missingLink(call));
                    break;
                }
                int ticks = net.multyfora.easyponders.ponder.TimelineClock.animationTicks(step);
                String args = switch (step.type) {
                    case InstructionRegistry.WORLD_HIDE_INDEPENDENT_SECTION ->
                        local + ", Facing." + Codegen.direction(step);
                    case InstructionRegistry.WORLD_MOVE_SECTION -> local + ", "
                            + Codegen.vec3Js(step.doubleArrayParam("offset", new double[]{0, 1, 0})) + ", " + ticks;
                    case InstructionRegistry.WORLD_ROTATE_SECTION -> local + ", "
                            + Codegen.num(step.doubleParam("rx", 0.0)) + ", "
                            + Codegen.num(step.doubleParam("ry", 90.0)) + ", "
                            + Codegen.num(step.doubleParam("rz", 0.0)) + ", " + ticks;
                    case InstructionRegistry.WORLD_CONFIGURE_CENTER_OF_ROTATION,
                         InstructionRegistry.WORLD_CONFIGURE_STABILIZATION -> local + ", "
                            + Codegen.vec3Js(step.doubleArrayParam("anchor", new double[]{2.5, 1.5, 2.5}));
                    case InstructionRegistry.WORLD_SHOW_SECTION_AND_MERGE -> selRef(scene, step)
                            + ", Facing." + Codegen.direction(step) + ", " + local;
                    default -> blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))
                            + ", Facing." + Codegen.direction(step) + ", " + local;
                };
                out.append(indent).append("scene.world.").append(call).append("(").append(args).append(");\n");
            }
            case InstructionRegistry.WORLD_SET_BLOCK -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world.setBlocks(")
                        .append("[").append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("], ")
                        .append(blockState(step)).append(", ")
                        .append(step.boolParam("particles", true)).append(");\n");
            }
            case InstructionRegistry.WORLD_REPLACE_BLOCKS -> {
                out.append(indent).append("// The last argument is 'spawn particles' on this target.\n");
                out.append(indent).append("scene.world.replaceBlocks(").append(selRef(scene, step)).append(", ")
                        .append(blockState(step)).append(", ")
                        .append(step.boolParam("particles", true)).append(");\n");
            }
            case InstructionRegistry.WORLD_SET_BLOCKS -> {
                out.append(indent).append("scene.world.setBlocks(").append(selRef(scene, step)).append(", ")
                        .append(blockState(step)).append(", ")
                        .append(step.boolParam("particles", true)).append(");\n");
            }
            case InstructionRegistry.WORLD_MODIFY_BLOCK,
                 InstructionRegistry.WORLD_CYCLE_BLOCK_PROPERTY,
                 InstructionRegistry.WORLD_MODIFY_BLOCKS,
                 InstructionRegistry.WORLD_SET_REDSTONE_POWER -> out.append(indent)
                    .append("// ").append(step.type)
                    .append(" needs a property/lambda the addon does not bind; export Java to keep this step.\n");
            case InstructionRegistry.WORLD_BREAK_PROGRESS -> out.append(indent)
                    .append("scene.world.incrementBlockBreakingProgress(")
                    .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(");\n");
            case InstructionRegistry.WORLD_MODIFY_BE_NBT -> {
                out.append(indent).append("// PonderJS's modifyBlockEntityNBT takes a callback. Export Java for a\n");
                out.append(indent).append("// typed copy, or hand-write, e.g.:\n");
                for (var edit : net.multyfora.easyponders.ponder.NbtEdits.rows(step)) {
                    out.append(indent).append("//   scene.world.modifyBlockEntityNBT(")
                            .append(selRef(scene, step)).append(", tag => tag.put")
                            .append(nbtSetter(edit.type())).append("('").append(Codegen.comment(edit.path()))
                            .append("', ").append(Codegen.comment(edit.value())).append("));\n");
                }
                if (net.multyfora.easyponders.ponder.NbtEdits.rows(step).isEmpty()) {
                    out.append(indent).append("//   (no typed rows; snbt '")
                            .append(Codegen.comment(step.stringParam("snbt", ""))).append("')\n");
                }
            }
            case InstructionRegistry.WORLD_MULTIPLY_KINETIC_SPEED -> out.append(indent)
                    .append(CREATE_LOCAL).append(".multiplyKineticSpeed(").append(selRef(scene, step)).append(", ")
                    .append(Codegen.num(step.doubleParam("factor", 2.0))).append(");\n");
            case InstructionRegistry.WORLD_DESTROY_BLOCK -> out.append(indent)
                    .append(CREATE_LOCAL).append(".destroyBlock(")
                    .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(");\n");
            case InstructionRegistry.WORLD_TOGGLE_REDSTONE -> out.append(indent)
                    .append("scene.world.toggleRedstonePower(").append(selRef(scene, step)).append(");\n");
            case InstructionRegistry.WORLD_SET_KINETIC_SPEED -> out.append(indent)
                    .append(CREATE_LOCAL).append(".setKineticSpeed(").append(selRef(scene, step)).append(", ")
                    .append(Codegen.num(step.doubleParam("rpm", 8.0))).append(");\n");
            case InstructionRegistry.CREATE_ROTATE_BEARING,
                 InstructionRegistry.CREATE_MOVE_PULLEY,
                 InstructionRegistry.CREATE_ANIMATE_BOGEY,
                 InstructionRegistry.CREATE_MOVE_DEPLOYER -> {
                String call = switch (step.type) {
                    case InstructionRegistry.CREATE_ROTATE_BEARING -> "rotateBearing";
                    case InstructionRegistry.CREATE_MOVE_PULLEY -> "movePulley";
                    case InstructionRegistry.CREATE_ANIMATE_BOGEY -> "animateBogey";
                    default -> "moveDeployer";
                };
                double amount = step.type.equals(InstructionRegistry.CREATE_ROTATE_BEARING)
                        ? step.doubleParam("angle", 90.0) : step.doubleParam("distance", 1.0);
                out.append(indent).append(CREATE_LOCAL).append(".").append(call).append("(")
                        .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(", ")
                        .append(Codegen.num(amount)).append(", ")
                        .append(net.multyfora.easyponders.ponder.TimelineClock.animationTicks(step)).append(");\n");
            }
            case InstructionRegistry.CREATE_REMOVE_ITEMS_FROM_BELT,
                 InstructionRegistry.CREATE_PROPAGATE_PIPE_CHANGE,
                 InstructionRegistry.CREATE_TOGGLE_CONTROLS -> {
                String call = switch (step.type) {
                    case InstructionRegistry.CREATE_REMOVE_ITEMS_FROM_BELT -> "removeItemsFromBelt";
                    case InstructionRegistry.CREATE_PROPAGATE_PIPE_CHANGE -> "propagatePipeChange";
                    default -> "toggleControls";
                };
                out.append(indent).append(CREATE_LOCAL).append(".").append(call).append("(")
                        .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(");\n");
            }
            case InstructionRegistry.CREATE_FLAP_FUNNEL -> out.append(indent)
                    .append(CREATE_LOCAL).append(".flapFunnel(")
                    .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(", ")
                    .append(step.boolParam("outward", true)).append(");\n");
            case InstructionRegistry.CREATE_CONNECT_CRAFTER_INVS -> out.append(indent)
                    .append(CREATE_LOCAL).append(".connectCrafterInvs(")
                    .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(", ")
                    .append(blockPos(step.intArrayParam("pos2", new int[]{0, 1, 0}))).append(");\n");
            case InstructionRegistry.OVERLAY_TEXT -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                int ticks = step.ticks > 0 ? step.ticks : 80;
                out.append(indent).append("scene.text(").append(ticks).append(", ")
                        .append(Codegen.jsString(step.stringParam("text", ""))).append(", ")
                        .append(Codegen.vec3Js(pos)).append(")\n");
                if (step.boolParam("shared", false)) {
                    out.append(indent).append("  .sharedText(")
                            .append(Codegen.jsString(step.stringParam("text", ""))).append(")\n");
                }
                if (!step.boolParam("anchored", true)) {
                    out.append(indent).append("  .independent(")
                            .append(step.intParam("independentY", 0)).append(")\n");
                } else if (step.boolParam("placeNearTarget", true)) {
                    out.append(indent).append("  .placeNearTarget()\n");
                }
                out.append(indent).append("  .colored(PonderPalette.").append(Codegen.palette(step)).append(")\n");
                if (step.keyframe || step.boolParam("keyframe", false)) {
                    out.append(indent).append("  .attachKeyFrame()\n");
                }
                out.append(indent).append("  ;\n");
            }
            case InstructionRegistry.OVERLAY_OUTLINE -> {
                int ticks = step.ticks > 0 ? step.ticks : 60;
                String text = step.stringParam("text", "");
                if (text.isBlank()) {
                    out.append(indent).append("scene.overlay.showOutline(PonderPalette.")
                            .append(Codegen.palette(step)).append(", ")
                            .append(Codegen.jsString(step.stringParam("selection", "sel"))).append(", ")
                            .append(selRef(scene, step)).append(", ").append(ticks).append(");\n");
                } else {
                    out.append(indent).append("scene.overlay.showOutlineWithText(")
                            .append(selRef(scene, step)).append(", ").append(ticks).append(")\n");
                    out.append(indent).append("  .text(").append(Codegen.jsString(text)).append(")\n");
                    out.append(indent).append("  .colored(PonderPalette.").append(Codegen.palette(step)).append(")\n");
                    if (step.boolParam("placeNearTarget", false)) {
                        out.append(indent).append("  .placeNearTarget()\n");
                    }
                    if (step.keyframe || step.boolParam("keyframe", true)) {
                        out.append(indent).append("  .attachKeyFrame()\n");
                    }
                    out.append(indent).append("  ;\n");
                }
            }
            case InstructionRegistry.OVERLAY_LINE -> {
                double[] from = step.doubleArrayParam("from", new double[]{0.5, 1.5, 0.5});
                double[] to = step.doubleArrayParam("to", new double[]{2.5, 1.5, 2.5});
                int ticks = step.ticks > 0 ? step.ticks : 60;
                String call = step.boolParam("big", false) ? "showBigLine" : "showLine";
                out.append(indent).append("scene.overlay.").append(call).append("(PonderPalette.")
                        .append(Codegen.palette(step))
                        .append(", ").append(Codegen.vec3Js(from)).append(", ").append(Codegen.vec3Js(to))
                        .append(", ").append(ticks).append(");\n");
            }
            case InstructionRegistry.OVERLAY_CHASE_BOX -> {
                double[] from = step.doubleArrayParam("from", new double[]{0.0, 0.0, 0.0});
                double[] to = step.doubleArrayParam("to", new double[]{1.0, 1.0, 1.0});
                int ticks = step.ticks > 0 ? step.ticks : 60;
                out.append(indent).append("scene.overlay.chaseBoundingBoxOutline(PonderPalette.")
                        .append(Codegen.palette(step)).append(", ")
                        .append(Codegen.jsString(step.stringParam("slot", "box"))).append(", AABB.of(")
                        .append(Codegen.num(from[0])).append(", ").append(Codegen.num(from[1])).append(", ")
                        .append(Codegen.num(from[2])).append(", ").append(Codegen.num(to[0])).append(", ")
                        .append(Codegen.num(to[1])).append(", ").append(Codegen.num(to[2])).append("), ")
                        .append(ticks).append(");\n");
            }
            case InstructionRegistry.OVERLAY_SCROLL_INPUT -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                int ticks = step.ticks > 0 ? step.ticks : 60;
                if (step.boolParam("centered", false)) {
                    out.append(indent).append("scene.overlay.showCenteredScrollInput(")
                            .append(blockPos(new int[]{(int) Math.floor(pos[0]), (int) Math.floor(pos[1]),
                                    (int) Math.floor(pos[2])}))
                            .append(", Facing.").append(Codegen.direction(step))
                            .append(", ").append(ticks).append(");\n");
                } else {
                    out.append(indent).append("scene.overlay.showScrollInput(")
                            .append(Codegen.vec3Js(pos)).append(", Facing.").append(Codegen.direction(step))
                            .append(", ").append(ticks).append(");\n");
                }
            }
            case InstructionRegistry.OVERLAY_REPEATER_INPUT -> out.append(indent)
                    .append("scene.overlay.showRepeaterScrollInput(")
                    .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(", ")
                    .append(step.ticks > 0 ? step.ticks : 60).append(");\n");
            case InstructionRegistry.OVERLAY_FILTER_SLOT -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                int ticks = step.ticks > 0 ? step.ticks : 60;
                String side = step.stringParam("side", "NONE").trim().toUpperCase(java.util.Locale.ROOT);
                if (!InstructionRegistry.DIRECTIONS.contains(side)) {
                    out.append(indent).append("scene.overlay.showFilterSlotInput(")
                            .append(Codegen.vec3Js(pos)).append(", ").append(ticks).append(");\n");
                } else {
                    out.append(indent).append("scene.overlay.showFilterSlotInput(")
                            .append(Codegen.vec3Js(pos)).append(", Facing.").append(side)
                            .append(", ").append(ticks).append(");\n");
                }
            }
            case InstructionRegistry.OVERLAY_CONTROLS -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                int ticks = step.ticks > 0 ? step.ticks : 60;
                out.append(indent).append("scene.showControls(").append(ticks).append(", ")
                        .append(Codegen.vec3Js(pos)).append(", PonderPointing.").append(pointing(step)).append(")\n");
                switch (step.stringParam("click", "RIGHT").trim().toUpperCase(java.util.Locale.ROOT)) {
                    case "LEFT" -> out.append(indent).append("  .leftClick()\n");
                    case "SCROLL" -> out.append(indent).append("  .scroll()\n");
                    case "NONE" -> {
                    }
                    default -> out.append(indent).append("  .rightClick()\n");
                }
                String item = step.stringParam("item", "").trim();
                if (!item.isEmpty()) {
                    out.append(indent).append("  .withItem(").append(itemJs(item)).append(")\n");
                }
                switch (step.stringParam("modifier", "NONE").trim().toUpperCase(java.util.Locale.ROOT)) {
                    case "SNEAK" -> out.append(indent).append("  .whileSneaking()\n");
                    case "CTRL" -> out.append(indent).append("  .whileCTRL()\n");
                    default -> {
                    }
                }
                String icon = step.stringParam("icon", "").trim();
                if (icon.matches("I_[A-Z0-9_]+")) {
                    out.append(indent).append("  .showing(AllIcons.").append(icon).append(")\n");
                } else if (!icon.isEmpty()) {
                    out.append(indent).append("  // icon '").append(Codegen.comment(icon))
                            .append("' is not an AllIcons constant; dropped\n");
                }
                out.append(indent).append("  ;\n");
            }
            case InstructionRegistry.EFFECT_PARTICLES -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                double[] motion = step.doubleArrayParam("motion", new double[]{0.0, 0.1, 0.0});
                String emitter = step.stringParam("emitter", "SIMPLE").equalsIgnoreCase("WITHIN_BLOCK_SPACE")
                        ? "particleEmitterWithinBlockSpace" : "simpleParticleEmitter";
                out.append(indent).append("scene.effects.emitParticles(").append(Codegen.vec3Js(pos)).append(",\n");
                out.append(indent).append("    scene.effects.").append(emitter).append("(")
                        .append(Codegen.jsString(net.multyfora.easyponders.ponder.Particles.normalize(
                                Codegen.particleId(step))))
                        .append(", ").append(Codegen.vec3Js(motion)).append("),\n");
                out.append(indent).append("    ").append(Codegen.num(step.doubleParam("count", 1.0))).append(", ")
                        .append(Math.max(1, step.intParam("cycles", 1))).append(");\n");
            }
            case InstructionRegistry.EFFECT_INDICATE_REDSTONE,
                 InstructionRegistry.EFFECT_INDICATE_SUCCESS,
                 InstructionRegistry.CREATE_ROTATION_SPEED_INDICATOR,
                 InstructionRegistry.CREATE_ROTATION_DIRECTION_INDICATOR -> {
                String call = switch (step.type) {
                    case InstructionRegistry.EFFECT_INDICATE_REDSTONE -> "indicateRedstone";
                    case InstructionRegistry.EFFECT_INDICATE_SUCCESS -> "indicateSuccess";
                    case InstructionRegistry.CREATE_ROTATION_SPEED_INDICATOR -> "rotationSpeedIndicator";
                    default -> "rotationDirectionIndicator";
                };
                out.append(indent).append(CREATE_EFFECTS).append(".").append(call).append("(")
                        .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(");\n");
            }
            case InstructionRegistry.EFFECT_REDSTONE_PARTICLES -> out.append(indent)
                    .append(CREATE_EFFECTS).append(".createRedstoneParticles(")
                    .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(", ")
                    .append(StoryboardCompiler.intColor(step, "color", 0xFF0000)).append(", ")
                    .append(step.intParam("amount", 10)).append(");\n");
            case InstructionRegistry.WORLD_CREATE_ITEM_ENTITY -> out.append(indent)
                    .append(declare(scene, step)).append("scene.world.createItemEntity(")
                    .append(Codegen.vec3Js(step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5}))).append(", ")
                    .append(Codegen.vec3Js(step.doubleArrayParam("motion", new double[]{0, 0, 0}))).append(", ")
                    .append(itemJs(step.stringParam("item", ""))).append(");\n");
            case InstructionRegistry.SPECIAL_MOVE_POI -> out.append(indent)
                    .append("scene.special.movePointOfInterest(")
                    .append(Codegen.vec3Js(step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5})))
                    .append(");\n");
            case InstructionRegistry.SPECIAL_MOVE_PARROT,
                 InstructionRegistry.SPECIAL_ROTATE_PARROT,
                 InstructionRegistry.SPECIAL_HIDE_ELEMENT -> {
                String call = switch (step.type) {
                    case InstructionRegistry.SPECIAL_MOVE_PARROT -> "moveParrot";
                    case InstructionRegistry.SPECIAL_ROTATE_PARROT -> "rotateParrot";
                    default -> "hideElement";
                };
                String local = linkRef(scene, step);
                if (local == null) {
                    out.append(indent).append(missingLink(call));
                    break;
                }
                int ticks = net.multyfora.easyponders.ponder.TimelineClock.animationTicks(step);
                String args = switch (step.type) {
                    case InstructionRegistry.SPECIAL_MOVE_PARROT -> local + ", "
                            + Codegen.vec3Js(step.doubleArrayParam("offset", new double[]{0, 1, 0})) + ", " + ticks;
                    case InstructionRegistry.SPECIAL_ROTATE_PARROT -> local + ", "
                            + Codegen.num(step.doubleParam("rx", 0.0)) + ", "
                            + Codegen.num(step.doubleParam("ry", 90.0)) + ", "
                            + Codegen.num(step.doubleParam("rz", 0.0)) + ", " + ticks;
                    default -> local + ", Facing." + Codegen.direction(step);
                };
                out.append(indent).append("scene.special.").append(call).append("(").append(args).append(");\n");
            }
            case InstructionRegistry.WORLD_CREATE_ENTITY,
                 InstructionRegistry.WORLD_MODIFY_ENTITY,
                 InstructionRegistry.WORLD_MODIFY_ENTITIES,
                 InstructionRegistry.WORLD_MODIFY_ENTITIES_INSIDE,
                 InstructionRegistry.SPECIAL_CREATE_BIRB,
                 InstructionRegistry.SPECIAL_CHANGE_BIRB_POSE,
                 InstructionRegistry.SPECIAL_CREATE_CART,
                 InstructionRegistry.SPECIAL_ROTATE_CART,
                 InstructionRegistry.SPECIAL_MOVE_CART -> out.append(indent)
                    .append("// ").append(step.type)
                    .append(" needs an entity factory or lambda with no script form; ")
                    .append("export Java to keep this step.\n");
            case InstructionRegistry.WORLD_RESTORE_BLOCKS -> out.append(indent)
                    .append("scene.world.restoreBlocks(").append(selRef(scene, step)).append(");\n");
            case InstructionRegistry.CREATE_CREATE_ITEM_ON_BELT,
                 InstructionRegistry.CREATE_CREATE_ITEM_ON_BELT_LIKE -> out.append(indent)
                    .append(step.type.equals(InstructionRegistry.CREATE_CREATE_ITEM_ON_BELT)
                            ? declare(scene, step) + CREATE_LOCAL + ".createItemOnBelt("
                            : CREATE_LOCAL + ".createItemOnBeltLike(")
                    .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(", Facing.")
                    .append(Codegen.direction(step)).append(", ")
                    .append(itemJs(step.stringParam("item", ""))).append(");\n");
            case InstructionRegistry.CREATE_STALL_BELT_ITEM,
                 InstructionRegistry.CREATE_CHANGE_BELT_ITEM,
                 InstructionRegistry.CREATE_CONDUCTOR_BIRB -> {
                String call = switch (step.type) {
                    case InstructionRegistry.CREATE_STALL_BELT_ITEM -> CREATE_LOCAL + ".stallBeltItem";
                    case InstructionRegistry.CREATE_CHANGE_BELT_ITEM -> CREATE_LOCAL + ".changeBeltItemTo";
                    default -> CREATE_SPECIAL + ".conductorBirb";
                };
                String local = linkRef(scene, step);
                if (local == null) {
                    out.append(indent).append(missingLink(call.substring(call.lastIndexOf('.') + 1)));
                    break;
                }
                String arg = switch (step.type) {
                    case InstructionRegistry.CREATE_STALL_BELT_ITEM -> String.valueOf(step.boolParam("stalled", true));
                    case InstructionRegistry.CREATE_CHANGE_BELT_ITEM -> itemJs(step.stringParam("item", ""));
                    default -> String.valueOf(step.boolParam("conductor", true));
                };
                out.append(indent).append(call).append("(").append(local).append(", ").append(arg).append(");\n");
            }
            case InstructionRegistry.CREATE_SET_FILTER_DATA -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append(CREATE_LOCAL).append(".setFilterData(util.select.position(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2])
                        .append("), BlockEntity, ").append(itemJs(step.stringParam("item", ""))).append(");\n");
            }
            case InstructionRegistry.CREATE_INSTRUCT_ARM -> out.append(indent)
                    .append(CREATE_LOCAL).append(".instructArm(")
                    .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(", ArmPhase.")
                    .append(JavaEmitter.armPhase(step)).append(", ")
                    .append(itemJs(step.stringParam("item", ""))).append(", ")
                    .append(step.intParam("targetPoint", 0)).append(");\n");
            case InstructionRegistry.CREATE_SET_CRAFTING_RESULT -> out.append(indent)
                    .append(CREATE_LOCAL).append(".setCraftingResult(")
                    .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(", ")
                    .append(itemJs(step.stringParam("item", ""))).append(");\n");
            case InstructionRegistry.CREATE_ANIMATE_TRAIN_STATION,
                 InstructionRegistry.CREATE_CONDUCTOR_BLAZE -> {
                boolean station = step.type.equals(InstructionRegistry.CREATE_ANIMATE_TRAIN_STATION);
                out.append(indent).append(CREATE_LOCAL).append(station ? ".animateTrainStation(" : ".conductorBlaze(")
                        .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(", ")
                        .append(step.boolParam(station ? "trainPresent" : "conductor", true)).append(");\n");
            }
            case InstructionRegistry.CREATE_CHANGE_SIGNAL_STATE -> out.append(indent)
                    .append(CREATE_LOCAL).append(".changeSignalState(")
                    .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(", SignalState.")
                    .append(JavaEmitter.signalState(step)).append(");\n");
            case InstructionRegistry.CREATE_SET_DISPLAY_BOARD_TEXT -> out.append(indent)
                    .append(CREATE_LOCAL).append(".setDisplayBoardText(")
                    .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(", ")
                    .append(step.intParam("line", 0)).append(", ")
                    .append(step.boolParam("translatable", false) ? "Text.translatable(" : "Text.literal(")
                    .append(Codegen.jsString(step.stringParam("text", ""))).append("));\n");
            case InstructionRegistry.CREATE_DYE_DISPLAY_BOARD -> out.append(indent)
                    .append(CREATE_LOCAL).append(".dyeDisplayBoard(")
                    .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(", ")
                    .append(step.intParam("line", 0)).append(", DyeColor.")
                    .append(Codegen.javaIdent(step.stringParam("color", "WHITE").toUpperCase(java.util.Locale.ROOT),
                            "WHITE"))
                    .append(");\n");
            case InstructionRegistry.CREATE_FLASH_DISPLAY_LINK -> out.append(indent)
                    .append(CREATE_LOCAL).append(".flashDisplayLink(")
                    .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(");\n");
            case InstructionRegistry.CREATE_BIRB_ON_TURNTABLE,
                 InstructionRegistry.CREATE_BIRB_ON_SPINNY_SHAFT -> out.append(indent)
                    .append(declare(scene, step)).append(CREATE_SPECIAL)
                    .append(step.type.equals(InstructionRegistry.CREATE_BIRB_ON_TURNTABLE)
                            ? ".birbOnTurntable(" : ".birbOnSpinnyShaft(")
                    .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(");\n");
            case InstructionRegistry.CREATE_SUPER_GLUE -> out.append(indent)
                    .append(CREATE_EFFECTS).append(".superGlue(")
                    .append(blockPos(step.intArrayParam("pos", new int[]{0, 1, 0}))).append(", Facing.")
                    .append(Codegen.direction(step)).append(", ")
                    .append(step.boolParam("fullBlock", true)).append(");\n");
            case InstructionRegistry.FLOW_BARRIER -> out.append(indent)
                    .append("// barrier '").append(Codegen.comment(step.stringParam("name", "barrier")))
                    .append("' (flattened away)\n");
            case InstructionRegistry.FLOW_REPEAT -> out.append(indent)
                    .append("// flow.repeat (expanded)\n");
            case InstructionRegistry.FLOW_CALL -> out.append(indent)
                    .append("// flow.call to macro '")
                    .append(Codegen.comment(step.stringParam("macro", ""))).append("' (expanded)\n");
            case InstructionRegistry.CUSTOM_CALLBACK,
                 InstructionRegistry.CUSTOM_RAW_JAVA,
                 InstructionRegistry.CUSTOM_INSTRUCTION -> out.append(indent)
                    .append("// ").append(step.type)
                    .append(" is a Java construct and has no script binding; export Java to keep it.\n");
            case InstructionRegistry.DEBUG_SCHEMATIC ->
                out.append(indent).append("scene.debug.debugSchematic();\n");
            case InstructionRegistry.CUSTOM_IMPORTED -> out.append(indent)
                    .append("// imported from ").append(Codegen.comment(step.stringParam("source", "")))
                    .append(": ").append(Codegen.comment(step.stringParam("label", "")))
                    .append(" - replays the original mod's code in game and has no exported form\n");
            default -> out.append(indent).append("// TODO: unknown step type ")
                    .append(Codegen.comment(String.valueOf(step.type))).append("\n");
        }
        return false;
    }

    private static String nbtSetter(String type) {
        return switch (type) {
            case "byte" -> "Byte";
            case "short" -> "Short";
            case "int" -> "Int";
            case "long" -> "Long";
            case "float" -> "Float";
            case "double" -> "Double";
            case "boolean", "bool" -> "Boolean";
            default -> "String";
        };
    }

    private static String selRef(ProjectModel.SceneDef scene, Step step) {
        String local = Codegen.selectionLocal(scene, step);
        return local != null ? local : Codegen.selectJs(scene, step);
    }

    private static String blockState(Step step) {
        return Codegen.jsString(
                net.multyfora.easyponders.ponder.BlockStates.normalize(Codegen.blockId(step)));
    }

    private static String pointing(Step step) {
        String raw = step.stringParam("pointing", "DOWN").trim().toUpperCase(java.util.Locale.ROOT);
        return switch (raw) {
            case "UP", "DOWN", "LEFT", "RIGHT" -> raw;
            default -> "DOWN";
        };
    }
}
